package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import com.growfin.document_generation.repository.DocTemplateRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentGenerationServiceImplTest {

    @Mock
    private DocTemplateRepository templateRepository;
    @Mock
    private TemplateRenderer templateRenderer;
    @Mock
    private PdfRenderer pdfRenderer;

    private DocumentGenerationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DocumentGenerationServiceImpl(templateRepository, templateRenderer, pdfRenderer);
    }

    @Test
    void rendersStoredTemplateAndConvertsItToPdf() {
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<p>{{number}}</p>", "", "{}");
        byte[] expectedPdf = new byte[] {37, 80, 68, 70, 45};
        when(templateRepository.findById(5L)).thenReturn(Optional.of(template));
        when(templateRenderer.render(template.getHtml(), template.getCss(), "{\"number\":\"INV-5\"}"))
                .thenReturn("<html><body>INV-5</body></html>");
        when(pdfRenderer.renderToPdf("<html><body>INV-5</body></html>")).thenReturn(expectedPdf);

        assertArrayEquals(expectedPdf, service.generatePdf(5L, "{\"number\":\"INV-5\"}"));
        verify(pdfRenderer).renderToPdf("<html><body>INV-5</body></html>");
    }

    @Test
    void rejectsUnknownTemplateId() {
        when(templateRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(TemplateNotFoundException.class, () -> service.generatePdf(99L, "{}"));
    }
}
