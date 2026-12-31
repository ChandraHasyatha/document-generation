package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.dto.DocumentTemplateSnapshot;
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
    private final TemplateVersionService templateVersionService;
    private final TemplateValidationService templateValidationService;

    public DocumentCreationServiceImpl(
            DocTemplateRepository templateRepository,
            DocumentRepository documentRepository,
            DocumentGenerationProducer documentGenerationProducer,
            TemplateVersionService templateVersionService,
            TemplateValidationService templateValidationService) {
        this.templateRepository = templateRepository;
        this.documentRepository = documentRepository;
        this.documentGenerationProducer = documentGenerationProducer;
        this.templateVersionService = templateVersionService;
        this.templateValidationService = templateValidationService;
    }

    @Override
    public DocumentCreationResponse createDocument(CreateDocumentRequest request) {
        DocTemplate template = templateRepository.findById(request.templateId())
                .orElseThrow(() -> new TemplateNotFoundException(request.templateId()));

        var currentVersion = templateVersionService.getCurrentVersion(template);
        templateValidationService.validate(currentVersion.getHtml(), request.data(), currentVersion.getType());
        Document document = new Document(template, request.data());
        document.setTemplateVersion(currentVersion);
        document.setTemplateSnapshot(DocumentTemplateSnapshot.capture(currentVersion).toMap());

        // Repository transactions commit request and template snapshot before publishing.
        document = documentRepository.saveAndFlush(document);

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
