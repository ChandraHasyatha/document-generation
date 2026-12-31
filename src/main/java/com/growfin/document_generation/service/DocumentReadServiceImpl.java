package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.DocumentDetailsResponse;
import com.growfin.document_generation.dto.DocumentPdfDownload;
import com.growfin.document_generation.dto.DocumentTemplateSnapshot;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.exception.DocumentFileNotFoundException;
import com.growfin.document_generation.exception.DocumentNotFoundException;
import com.growfin.document_generation.exception.DocumentNotReadyException;
import com.growfin.document_generation.exception.DocumentTemplateSnapshotNotFoundException;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.storage.DocumentObjectNotFoundException;
import com.growfin.document_generation.storage.DocumentStorage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentReadServiceImpl implements DocumentReadService {

    private final DocumentRepository documentRepository;
    private final DocumentStorage documentStorage;

    public DocumentReadServiceImpl(DocumentRepository documentRepository, DocumentStorage documentStorage) {
        this.documentRepository = documentRepository;
        this.documentStorage = documentStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentDetailsResponse getDetails(Long documentId) {
        return DocumentDetailsResponse.from(findDocument(documentId));
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentTemplateSnapshot getTemplateSnapshot(Long documentId) {
        Document document = findDocument(documentId);
        if (document.getTemplateSnapshot() == null) {
            throw new DocumentTemplateSnapshotNotFoundException(documentId);
        }
        return DocumentTemplateSnapshot.fromMap(document.getTemplateSnapshot());
    }

    @Override
    public DocumentPdfDownload downloadPdf(Long documentId) {
        Document document = findDocument(documentId);
        if (document.getStatus() != DocumentStatus.READY) {
            throw new DocumentNotReadyException(documentId, document.getStatus());
        }
        if (document.getFileKey() == null || document.getFileKey().isBlank()) {
            throw new DocumentFileNotFoundException(documentId);
        }

        try {
            byte[] content = documentStorage.read(document.getFileKey());
            if (content == null || content.length == 0) {
                throw new DocumentFileNotFoundException(documentId);
            }
            return new DocumentPdfDownload(content, "document-" + documentId + ".pdf");
        } catch (DocumentObjectNotFoundException missingObject) {
            throw new DocumentFileNotFoundException(documentId);
        }
    }

    private Document findDocument(Long documentId) {
        if (documentId == null || documentId < 1) {
            throw new DocumentNotFoundException(documentId);
        }
        return documentRepository.findWithTemplateById(documentId)
                .orElseThrow(() -> new DocumentNotFoundException(documentId));
    }
}
