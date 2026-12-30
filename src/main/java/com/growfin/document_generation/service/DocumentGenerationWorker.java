package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.storage.DocumentStorage;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/** Coordinates a single persisted document through render, store, and status update. */
@Service
public class DocumentGenerationWorker {

    private final DocumentRepository documentRepository;
    private final TemplateRenderer templateRenderer;
    private final PdfRenderer pdfRenderer;
    private final PdfPageCounter pdfPageCounter;
    private final DocumentStorage documentStorage;
    private final ObjectMapper objectMapper;

    public DocumentGenerationWorker(
            DocumentRepository documentRepository,
            TemplateRenderer templateRenderer,
            PdfRenderer pdfRenderer,
            PdfPageCounter pdfPageCounter,
            DocumentStorage documentStorage,
            ObjectMapper objectMapper) {
        this.documentRepository = documentRepository;
        this.templateRenderer = templateRenderer;
        this.pdfRenderer = pdfRenderer;
        this.pdfPageCounter = pdfPageCounter;
        this.documentStorage = documentStorage;
        this.objectMapper = objectMapper;
    }

    public void process(DocumentGenerationMessage message) {
        if (message == null) {
            throw new IllegalArgumentException("Document generation message is required");
        }
        Long documentId = documentIdFrom(message.metadata());

        int claimed = documentRepository.claimForRendering(
                documentId, DocumentStatus.QUEUED, DocumentStatus.FAILED, DocumentStatus.RENDERING);
        if (claimed == 0) {
            handleUnclaimedDocument(documentId);
            return;
        }

        try {
            Document document = documentRepository.findWithTemplateById(documentId)
                    .orElseThrow(() -> new IllegalArgumentException("Document " + documentId + " was not found"));
            DocTemplate template = document.getTemplate();
            if (template == null || !message.templateId().equals(template.getId())) {
                throw new IllegalArgumentException("Message templateId does not match document " + documentId);
            }

            String jsonData = objectMapper.writeValueAsString(document.getRequestData());
            String renderedHtml = templateRenderer.render(template.getHtml(), template.getCss(), jsonData);
            byte[] pdfBytes = pdfRenderer.renderToPdf(renderedHtml);
            int pages = pdfPageCounter.countPages(pdfBytes);
            String fileKey = documentStorage.store(documentId, pdfBytes);

            int completed = documentRepository.markReady(
                    documentId,
                    fileKey,
                    (long) pdfBytes.length,
                    pages,
                    LocalDateTime.now(),
                    DocumentStatus.RENDERING,
                    DocumentStatus.READY);
            if (completed != 1) {
                throw new IllegalStateException("Document " + documentId + " left RENDERING before completion");
            }
        } catch (RuntimeException processingFailure) {
            markFailed(documentId, processingFailure);
            throw processingFailure;
        }
    }

    private Long documentIdFrom(Map<String, String> metadata) {
        String documentId = metadata == null ? null : metadata.get("documentId");
        try {
            long parsed = Long.parseLong(documentId);
            if (parsed <= 0) {
                throw new NumberFormatException("documentId must be positive");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Message metadata must contain a positive documentId", exception);
        }
    }

    private void handleUnclaimedDocument(Long documentId) {
        Document current = documentRepository.findWithTemplateById(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document " + documentId + " was not found"));
        if (current.getStatus() == DocumentStatus.READY || current.getStatus() == DocumentStatus.RENDERING) {
            return;
        }
        throw new IllegalStateException(
                "Document " + documentId + " could not be claimed from status " + current.getStatus());
    }

    private void markFailed(Long documentId, RuntimeException processingFailure) {
        String error = processingFailure.getMessage();
        if (error == null || error.isBlank()) {
            error = processingFailure.getClass().getSimpleName();
        }
        try {
            int updated = documentRepository.markFailed(
                    documentId, error, LocalDateTime.now(), DocumentStatus.RENDERING, DocumentStatus.FAILED);
            if (updated != 1) {
                processingFailure.addSuppressed(
                        new IllegalStateException("Could not update document " + documentId + " to FAILED"));
            }
        } catch (RuntimeException statusFailure) {
            processingFailure.addSuppressed(statusFailure);
        }
    }
}
