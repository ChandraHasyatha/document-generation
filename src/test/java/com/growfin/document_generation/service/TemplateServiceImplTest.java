package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.dto.TemplateRequest;
import com.growfin.document_generation.dto.TemplateResponse;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.DuplicateTemplateNameException;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import com.growfin.document_generation.repository.DocTemplateRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TemplateServiceImplTest {

    @Mock
    private DocTemplateRepository templateRepository;

    private TemplateServiceImpl templateService;

    @BeforeEach
    void setUp() {
        templateService = new TemplateServiceImpl(templateRepository);
    }

    @Test
    void createTemplatePersistsTemplateWhenNameIsAvailable() {
        TemplateRequest request = validRequest("Invoice");
        when(templateRepository.existsByName("Invoice")).thenReturn(false);
        when(templateRepository.saveAndFlush(any(DocTemplate.class))).thenAnswer(invocation -> {
            DocTemplate saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        TemplateResponse response = templateService.createTemplate(request);

        assertEquals(7L, response.id());
        assertEquals("Invoice", response.name());
        assertEquals(TemplateType.INVOICE, response.type());
        verify(templateRepository).saveAndFlush(any(DocTemplate.class));
    }

    @Test
    void createTemplateRejectsDuplicateName() {
        when(templateRepository.existsByName("Invoice")).thenReturn(true);

        assertThrows(DuplicateTemplateNameException.class,
                () -> templateService.createTemplate(validRequest("Invoice")));

        verify(templateRepository, never()).saveAndFlush(any(DocTemplate.class));
    }

    @Test
    void getTemplateByIdRejectsMissingTemplate() {
        when(templateRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(TemplateNotFoundException.class, () -> templateService.getTemplateById(99L));
    }

    @Test
    void updateTemplateRejectsNameUsedByAnotherTemplate() {
        DocTemplate existing = new DocTemplate("Old name", TemplateType.INVOICE, "<html/>", "", "{}");
        existing.setId(7L);
        when(templateRepository.findById(7L)).thenReturn(Optional.of(existing));
        when(templateRepository.existsByName("New name")).thenReturn(true);

        assertThrows(DuplicateTemplateNameException.class,
                () -> templateService.updateTemplate(7L, validRequest("New name")));

        verify(templateRepository, never()).saveAndFlush(any(DocTemplate.class));
    }

    @Test
    void deleteTemplateRejectsMissingTemplate() {
        when(templateRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(TemplateNotFoundException.class, () -> templateService.deleteTemplate(99L));

        verify(templateRepository, never()).delete(any(DocTemplate.class));
    }

    private TemplateRequest validRequest(String name) {
        return new TemplateRequest(name, TemplateType.INVOICE, "<html><body>Invoice</body></html>", "", "{\"number\":\"INV-1\"}");
    }
}
