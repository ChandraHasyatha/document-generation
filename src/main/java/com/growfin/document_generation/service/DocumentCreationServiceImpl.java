package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.exception.DocumentGenerationPublishException;
import com.growfin.document_generation.exception.DocumentQueueException;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocumentRepository;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class DocumentCreationServiceImpl implements DocumentCreationService {

    private final DocTemplateRepository templateRepository;
    private final DocumentRepository documentRepository;
    private final DocumentGenerationProducer documentGenerationProducer;

    public DocumentCreationServiceImpl(
            DocTemplateRepository templateRepository,
            DocumentRepository documentRepository,
            DocumentGenerationProducer documentGenerationProducer) {
        this.templateRepository = templateRepository;
        this.documentRepository = documentRepository;
        this.documentGenerationProducer = documentGenerationProducer;
    }

    @Override
    public DocumentCreationResponse createDocument(CreateDocumentRequest request) {
        DocTemplate template = templateRepository.findById(request.templateId())
                .orElseThrow(() -> new TemplateNotFoundException(request.templateId()));

        // Repository transactions commit this write before the message is sent.
        Document document = documentRepository.saveAndFlush(new Document(template, request.data()));

        try {
            documentGenerationProducer.publish(
                    template.getId(), Map.of("documentId", document.getId().toString()));
        } catch (DocumentGenerationPublishException publishFailure) {
            boolean statusUpdateFailed = markFailed(document, publishFailure);
            throw new DocumentQueueException(document.getId(), publishFailure, statusUpdateFailed);
        }

        return DocumentCreationResponse.from(document);
    }

    private boolean markFailed(Document document, DocumentGenerationPublishException publishFailure) {
        document.setStatus(DocumentStatus.FAILED);
        document.setLastError(publishFailure.getMessage());
        document.setFinishedAt(LocalDateTime.now());
        try {
            documentRepository.saveAndFlush(document);
            return false;
        } catch (RuntimeException statusUpdateFailure) {
            publishFailure.addSuppressed(statusUpdateFailure);
            return true;
        }
    }
}
