package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.DocumentHistoryResponse;
import com.growfin.document_generation.entity.DocumentStatus;

/** Reads paginated document history. */
public interface DocumentHistoryService {

    DocumentHistoryResponse findHistory(int page, int size, DocumentStatus status, Long templateId);
}
