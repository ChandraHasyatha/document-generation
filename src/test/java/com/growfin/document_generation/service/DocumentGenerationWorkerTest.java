package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.storage.DocumentStorage;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class DocumentGenerationWorkerTest {

    private static final Long DOCUMENT_ID = 71L;
    private static final Long TEMPLATE_ID = 42L;
    private static final byte[] PDF_BYTES = "%PDF-test".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private TemplateRenderer templateRenderer;

    @Mock
    private PdfRenderer pdfRenderer;

    @Mock
    private PdfPageCounter pdfPageCounter;

    @Mock
    private DocumentStorage documentStorage;

    private DocumentGenerationWorker worker;
    private DocumentGenerationMessage message;
    private Document document;

    @BeforeEach
    void setUp() {
        worker = new DocumentGenerationWorker(
                documentRepository, templateRenderer, pdfRenderer, pdfPageCounter, documentStorage, new ObjectMapper());
        message = new DocumentGenerationMessage(
                UUID.randomUUID(), TEMPLATE_ID, Instant.parse("2026-12-30T00:00:00Z"),
                Map.of("documentId", DOCUMENT_ID.toString()));
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<p>{{number}}</p>", "body {}", "{}");
        template.setId(TEMPLATE_ID);
        document = new Document(template, Map.of("number", "INV-71"));
        document.setId(DOCUMENT_ID);
    }

    @Test
    void claimsRendersCountsStoresAndMarksDocumentReady() {
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(templateRenderer.render("<p>{{number}}</p>", "body {}", "{\"number\":\"INV-71\"}"))
                .thenReturn("<html>rendered</html>");
        when(pdfRenderer.renderToPdf("<html>rendered</html>")).thenReturn(PDF_BYTES);
        when(pdfPageCounter.countPages(PDF_BYTES)).thenReturn(2);
        when(documentStorage.store(DOCUMENT_ID, PDF_BYTES)).thenReturn("documents/71.pdf");
        when(documentRepository.markReady(
                eq(DOCUMENT_ID), eq("documents/71.pdf"), eq((long) PDF_BYTES.length), eq(2), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.READY))).thenReturn(1);

        worker.process(message);

        InOrder order = inOrder(documentRepository, templateRenderer, pdfRenderer, pdfPageCounter, documentStorage);
        order.verify(documentRepository).claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING);
        order.verify(documentRepository).findWithTemplateById(DOCUMENT_ID);
        order.verify(templateRenderer).render("<p>{{number}}</p>", "body {}", "{\"number\":\"INV-71\"}");
        order.verify(pdfRenderer).renderToPdf("<html>rendered</html>");
        order.verify(pdfPageCounter).countPages(PDF_BYTES);
        order.verify(documentStorage).store(DOCUMENT_ID, PDF_BYTES);
        order.verify(documentRepository).markReady(
                eq(DOCUMENT_ID), eq("documents/71.pdf"), eq((long) PDF_BYTES.length), eq(2), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.READY));
        verify(documentRepository, never()).markFailed(any(), any(), any(), any(), any());
    }

    @Test
    void missingDocumentPropagatesFailure() {
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(0);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> worker.process(message));

        verify(templateRenderer, never()).render(any(), any(), any());
        verify(documentStorage, never()).store(any(), any());
    }

    @Test
    void renderingFailureMarksDocumentFailedAndPropagates() {
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(templateRenderer.render(any(), any(), any())).thenThrow(new IllegalStateException("renderer unavailable"));
        when(documentRepository.markFailed(
                eq(DOCUMENT_ID), eq("renderer unavailable"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED))).thenReturn(1);

        assertThrows(IllegalStateException.class, () -> worker.process(message));

        verify(documentRepository).markFailed(
                eq(DOCUMENT_ID), eq("renderer unavailable"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED));
        verify(pdfRenderer, never()).renderToPdf(any());
        verify(documentStorage, never()).store(any(), any());
    }

    @Test
    void storageFailureMarksDocumentFailedAndPropagates() {
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(templateRenderer.render(any(), any(), any())).thenReturn("<html>rendered</html>");
        when(pdfRenderer.renderToPdf("<html>rendered</html>")).thenReturn(PDF_BYTES);
        when(pdfPageCounter.countPages(PDF_BYTES)).thenReturn(1);
        when(documentStorage.store(DOCUMENT_ID, PDF_BYTES)).thenThrow(new IllegalStateException("storage unavailable"));
        when(documentRepository.markFailed(
                eq(DOCUMENT_ID), eq("storage unavailable"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED))).thenReturn(1);

        assertThrows(IllegalStateException.class, () -> worker.process(message));

        verify(documentRepository).markFailed(
                eq(DOCUMENT_ID), eq("storage unavailable"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED));
    }

    @Test
    void duplicateDeliverySkipsReadyDocumentWithoutRenderingOrStorage() {
        document.setStatus(DocumentStatus.READY);
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(0);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));

        worker.process(message);

        verify(templateRenderer, never()).render(any(), any(), any());
        verify(pdfRenderer, never()).renderToPdf(any());
        verify(documentStorage, never()).store(any(), any());
        verify(documentRepository, never()).markReady(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void duplicateDeliverySkipsDocumentAlreadyRendering() {
        document.setStatus(DocumentStatus.RENDERING);
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(0);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));

        worker.process(message);

        verify(templateRenderer, never()).render(any(), any(), any());
        verify(documentStorage, never()).store(any(), any());
    }

    @Test
    void invalidMessageDocumentMetadataIsRejected() {
        DocumentGenerationMessage invalid = new DocumentGenerationMessage(
                UUID.randomUUID(), TEMPLATE_ID, Instant.now(), Map.of());

        assertThrows(IllegalArgumentException.class, () -> worker.process(invalid));

        verify(documentRepository, never()).claimForRendering(any(), any(), any(), any());
    }
}
