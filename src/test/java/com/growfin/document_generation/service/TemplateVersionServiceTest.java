package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.DocTemplateVersion;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocTemplateVersionRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TemplateVersionServiceTest {

    @Mock
    private DocTemplateVersionRepository versionRepository;

    @Mock
    private DocTemplateRepository templateRepository;

    @Test
    void createsIncrementingVersionsAndLeavesPreviousContentUnchanged() {
        TemplateVersionService service = new TemplateVersionService(versionRepository, templateRepository);
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<h1>v1</h1>", "", "{}");
        template.setId(7L);
        when(versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(7L))
                .thenReturn(Optional.empty());
        when(versionRepository.saveAndFlush(any(DocTemplateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(templateRepository.saveAndFlush(template)).thenReturn(template);

        DocTemplateVersion first = service.createNextVersion(template);
        template.setHtml("<h1>v2</h1>");
        when(versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(7L))
                .thenReturn(Optional.of(first));

        DocTemplateVersion second = service.createNextVersion(template);

        assertEquals(1, first.getVersionNumber());
        assertEquals("<h1>v1</h1>", first.getHtml());
        assertEquals(2, second.getVersionNumber());
        assertEquals("<h1>v2</h1>", second.getHtml());
        assertEquals(2, template.getCurrentVersionNumber());
    }

    @Test
    void returnsVersionMatchingTheCurrentPointer() {
        TemplateVersionService service = new TemplateVersionService(versionRepository, templateRepository);
        DocTemplate template = template();
        template.setCurrentVersionNumber(2);
        DocTemplateVersion current = version(template, 2);
        when(versionRepository.findByTemplateIdAndVersionNumber(7L, 2)).thenReturn(Optional.of(current));

        assertSame(current, service.getCurrentVersion(template));

        verify(versionRepository, never()).findTopByTemplateIdOrderByVersionNumberDesc(7L);
        verify(templateRepository, never()).saveAndFlush(any(DocTemplate.class));
    }

    @Test
    void repairsMissingCurrentPointerFromLatestVersion() {
        TemplateVersionService service = new TemplateVersionService(versionRepository, templateRepository);
        DocTemplate template = template();
        DocTemplateVersion latest = version(template, 4);
        when(versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(7L)).thenReturn(Optional.of(latest));
        when(templateRepository.saveAndFlush(template)).thenReturn(template);

        assertSame(latest, service.getCurrentVersion(template));

        assertEquals(4, template.getCurrentVersionNumber());
        verify(templateRepository).saveAndFlush(template);
    }

    @Test
    void reportsBrokenPositiveCurrentPointerInsteadOfSilentlyFallingBack() {
        TemplateVersionService service = new TemplateVersionService(versionRepository, templateRepository);
        DocTemplate template = template();
        template.setCurrentVersionNumber(3);
        when(versionRepository.findByTemplateIdAndVersionNumber(7L, 3)).thenReturn(Optional.empty());

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> service.getCurrentVersion(template));

        assertEquals("Current template version 3 is missing for template 7", failure.getMessage());
        verify(versionRepository, never()).findTopByTemplateIdOrderByVersionNumberDesc(7L);
    }

    @Test
    void createsVersionOneWhenNoCurrentOrHistoricalVersionExists() {
        TemplateVersionService service = new TemplateVersionService(versionRepository, templateRepository);
        DocTemplate template = template();
        when(versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(7L)).thenReturn(Optional.empty());
        when(versionRepository.saveAndFlush(any(DocTemplateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(templateRepository.saveAndFlush(template)).thenReturn(template);

        DocTemplateVersion created = service.getCurrentVersion(template);

        assertEquals(1, created.getVersionNumber());
        assertEquals(1, template.getCurrentVersionNumber());
        verify(versionRepository).saveAndFlush(any(DocTemplateVersion.class));
        verify(templateRepository).saveAndFlush(template);
    }

    @Test
    void createsVersionOneWhenLegacyPointerIsNull() {
        TemplateVersionService service = new TemplateVersionService(versionRepository, templateRepository);
        DocTemplate template = template();
        template.setCurrentVersionNumber(null);
        when(versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(7L)).thenReturn(Optional.empty());
        when(versionRepository.saveAndFlush(any(DocTemplateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(templateRepository.saveAndFlush(template)).thenReturn(template);

        DocTemplateVersion created = service.getCurrentVersion(template);

        assertEquals(1, created.getVersionNumber());
        assertEquals(1, template.getCurrentVersionNumber());
    }

    private DocTemplate template() {
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<h1>invoice</h1>", "", "{}");
        template.setId(7L);
        return template;
    }

    private DocTemplateVersion version(DocTemplate template, int versionNumber) {
        return new DocTemplateVersion(template, versionNumber, template.getName(), template.getType(),
                template.getHtml(), template.getCss(), template.getSampleData());
    }
}
