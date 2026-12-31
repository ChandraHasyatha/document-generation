package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.DocumentHistoryResponse;
import com.growfin.document_generation.entity.DocumentStatus;
import java.time.LocalDate;

/** Reads paginated document history. */
public interface DocumentHistoryService {

    DocumentHistoryResponse findHistory(
            int page, int size, DocumentStatus status, Long templateId, LocalDate startDate, LocalDate endDate);
}
