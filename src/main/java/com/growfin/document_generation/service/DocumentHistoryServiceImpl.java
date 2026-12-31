package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.DocumentHistoryItemResponse;
import com.growfin.document_generation.dto.DocumentHistoryResponse;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.exception.InvalidDocumentQueryException;
import com.growfin.document_generation.repository.DocumentRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentHistoryServiceImpl implements DocumentHistoryService {

    public static final int MAX_PAGE_SIZE = 100;

    private final DocumentRepository documentRepository;

    public DocumentHistoryServiceImpl(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentHistoryResponse findHistory(
            int page, int size, DocumentStatus status, Long templateId, LocalDate startDate, LocalDate endDate) {
        if (page < 0) {
            throw new InvalidDocumentQueryException("page must be zero or greater");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidDocumentQueryException("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        if (templateId != null && templateId < 1) {
            throw new InvalidDocumentQueryException("templateId must be a positive integer");
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new InvalidDocumentQueryException("startDate must be on or before endDate");
        }

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        LocalDateTime startInclusive = startDate == null ? null : startDate.atStartOfDay();
        LocalDateTime endExclusive = endDate == null ? null
                : endDate.equals(LocalDate.MAX) ? LocalDateTime.MAX : endDate.plusDays(1).atStartOfDay();
        Page<Document> documents = documentRepository.findHistory(status, templateId, startInclusive, endExclusive, pageable);
        return new DocumentHistoryResponse(
                documents.getContent().stream().map(DocumentHistoryItemResponse::from).toList(),
                documents.getNumber(),
                documents.getSize(),
                documents.getTotalElements(),
                documents.getTotalPages());
    }
}
