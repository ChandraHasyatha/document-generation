package com.growfin.document_generation.dto;

import java.util.List;

/** A page of document history and its pagination metadata. */
public record DocumentHistoryResponse(
        List<DocumentHistoryItemResponse> content,
        int currentPage,
        int pageSize,
        long totalElements,
        int totalPages) {
}
