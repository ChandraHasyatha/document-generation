package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.dto.DocumentTemplateSnapshot;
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

    @Mock
    private TemplateValidationService templateValidationService;

    private DocumentGenerationWorker worker;
    private DocumentGenerationMessage message;
    private Document document;

    @BeforeEach
    void setUp() {
        worker = new DocumentGenerationWorker(
                documentRepository, templateRenderer, pdfRenderer, pdfPageCounter, documentStorage, new ObjectMapper(),
                templateValidationService);
        org.mockito.Mockito.lenient().when(templateValidationService.validateAndPrepare(any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));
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
    void rendersSavedSnapshotEvenWhenCurrentTemplateContentHasChanged() {
        document.getTemplate().setHtml("<h1>current template v2</h1>");
        document.getTemplate().setCss("h1 { color: blue; }");
        document.setTemplateSnapshot(new DocumentTemplateSnapshot(
                TEMPLATE_ID, 1, "Invoice", TemplateType.INVOICE,
                "<h1>snapshot template v1</h1>", "h1 { color: black; }", "{}",
                java.time.LocalDateTime.parse("2026-12-30T10:00:00")).toMap());
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(templateRenderer.render("<h1>snapshot template v1</h1>", "h1 { color: black; }", "{\"number\":\"INV-71\"}"))
                .thenReturn("<html>snapshot output</html>");
        when(pdfRenderer.renderToPdf("<html>snapshot output</html>")).thenReturn(PDF_BYTES);
        when(pdfPageCounter.countPages(PDF_BYTES)).thenReturn(1);
        when(documentStorage.store(DOCUMENT_ID, PDF_BYTES)).thenReturn("documents/71.pdf");
        when(documentRepository.markReady(
                eq(DOCUMENT_ID), eq("documents/71.pdf"), eq((long) PDF_BYTES.length), eq(1), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.READY))).thenReturn(1);

        worker.process(message);

        verify(templateRenderer).render(
                "<h1>snapshot template v1</h1>", "h1 { color: black; }", "{\"number\":\"INV-71\"}");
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
    void claimFailureMarksQueuedDocumentFailedAndPropagates() {
        IllegalStateException claimFailure = new IllegalStateException("claim update unavailable");
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING))
                .thenThrow(claimFailure);
        when(documentRepository.markClaimFailed(
                eq(DOCUMENT_ID), eq("claim update unavailable"), any(),
                eq(DocumentStatus.QUEUED), eq(DocumentStatus.FAILED))).thenReturn(1);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> worker.process(message));

        assertSame(claimFailure, thrown);
        verify(documentRepository).markClaimFailed(
                eq(DOCUMENT_ID), eq("claim update unavailable"), any(),
                eq(DocumentStatus.QUEUED), eq(DocumentStatus.FAILED));
        verify(documentRepository, never()).findWithTemplateById(DOCUMENT_ID);
        verify(documentRepository, never()).markFailed(any(), any(), any(), any(), any());
        verify(templateRenderer, never()).render(any(), any(), any());
        verify(documentStorage, never()).store(any(), any());
    }

    @Test
    void claimFailurePreservesOriginalExceptionWhenFailureStatusCannotBeUpdated() {
        IllegalStateException claimFailure = new IllegalStateException("claim update unavailable");
        RuntimeException statusFailure = new IllegalStateException("status update unavailable");
        when(documentRepository.claimForRendering(
                DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING))
                .thenThrow(claimFailure);
        when(documentRepository.markClaimFailed(
                eq(DOCUMENT_ID), eq("claim update unavailable"), any(),
                eq(DocumentStatus.QUEUED), eq(DocumentStatus.FAILED))).thenThrow(statusFailure);

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> worker.process(message));

        assertSame(claimFailure, thrown);
        assertEquals(1, thrown.getSuppressed().length);
        assertSame(statusFailure, thrown.getSuppressed()[0]);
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

    @Test
    void rejectsNullMessagesAndInvalidDocumentIds() {
        assertThrows(IllegalArgumentException.class, () -> worker.process(null));
        var nullMetadata = new DocumentGenerationMessage(UUID.randomUUID(), TEMPLATE_ID, Instant.now(), null);
        var zeroId = new DocumentGenerationMessage(UUID.randomUUID(), TEMPLATE_ID, Instant.now(), Map.of("documentId", "0"));
        assertThrows(IllegalArgumentException.class, () -> worker.process(nullMetadata));
        assertThrows(IllegalArgumentException.class, () -> worker.process(zeroId));
        verify(documentRepository, never()).claimForRendering(any(), any(), any(), any());
    }

    @Test
    void rejectsUnclaimedNonterminalDocumentsAndTemplateMismatches() {
        when(documentRepository.claimForRendering(DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(0);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        assertThrows(IllegalStateException.class, () -> worker.process(message));

        when(documentRepository.claimForRendering(DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        DocTemplate different = new DocTemplate("Other", TemplateType.INVOICE, "<p/>", "", "{}");
        different.setId(99L);
        document.setTemplate(different);
        assertThrows(IllegalArgumentException.class, () -> worker.process(message));
        verify(documentRepository, org.mockito.Mockito.atLeastOnce()).markFailed(eq(DOCUMENT_ID), any(), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED));
    }

    @Test
    void marksSnapshotMismatchAndCompletionRaceAsFailures() {
        document.setTemplateSnapshot(new DocumentTemplateSnapshot(99L, 1, "Other", TemplateType.INVOICE,
                "<p/>", "", "{}", java.time.LocalDateTime.now()).toMap());
        when(documentRepository.claimForRendering(DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(documentRepository.markFailed(eq(DOCUMENT_ID), any(), any(), eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED))).thenReturn(1);
        assertThrows(IllegalStateException.class, () -> worker.process(message));

        document.setTemplateSnapshot(null);
        when(templateRenderer.render(any(), any(), any())).thenReturn("<html/>");
        when(pdfRenderer.renderToPdf(any())).thenReturn(PDF_BYTES);
        when(pdfPageCounter.countPages(PDF_BYTES)).thenReturn(1);
        when(documentStorage.store(DOCUMENT_ID, PDF_BYTES)).thenReturn("documents/71.pdf");
        when(documentRepository.markReady(eq(DOCUMENT_ID), any(), any(), any(), any(), any(), any())).thenReturn(0);
        assertThrows(IllegalStateException.class, () -> worker.process(message));
        verify(documentRepository, org.mockito.Mockito.atLeast(2)).markFailed(eq(DOCUMENT_ID), any(), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED));
    }

    @Test
    void claimedDocumentMissingFromRepositoryIsFailedAndPropagated() {
        when(documentRepository.claimForRendering(DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.empty());
        when(documentRepository.markFailed(eq(DOCUMENT_ID), any(), any(), eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED))).thenReturn(1);
        assertThrows(IllegalArgumentException.class, () -> worker.process(message));
        verify(documentRepository).markFailed(eq(DOCUMENT_ID), org.mockito.ArgumentMatchers.contains("was not found"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED));
    }

    @Test
    void usesExceptionTypeWhenFailureHasNoMessageAndKeepsStatusUpdateFailureSuppressed() {
        when(documentRepository.claimForRendering(DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(templateRenderer.render(any(), any(), any())).thenThrow(new IllegalStateException());
        when(documentRepository.markFailed(eq(DOCUMENT_ID), eq("IllegalStateException"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED))).thenReturn(0);

        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> worker.process(message));

        assertEquals(1, failure.getSuppressed().length);
        assertTrue(failure.getSuppressed()[0].getMessage().toLowerCase().contains("could not update"));
    }

    @Test
    void preservesFailureWhenStatusUpdateThrows() {
        RuntimeException persistenceFailure = new IllegalStateException("database write failed");
        when(documentRepository.claimForRendering(DOCUMENT_ID, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING)).thenReturn(1);
        when(documentRepository.findWithTemplateById(DOCUMENT_ID)).thenReturn(Optional.of(document));
        when(templateRenderer.render(any(), any(), any())).thenThrow(new IllegalArgumentException("template failed"));
        when(documentRepository.markFailed(eq(DOCUMENT_ID), eq("template failed"), any(),
                eq(DocumentStatus.RENDERING), eq(DocumentStatus.FAILED))).thenThrow(persistenceFailure);

        IllegalArgumentException original = assertThrows(IllegalArgumentException.class, () -> worker.process(message));

        assertEquals(1, original.getSuppressed().length);
        assertSame(persistenceFailure, original.getSuppressed()[0]);
    }
}
