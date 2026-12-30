package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import java.time.LocalDateTime;

/** Public document history fields, without exposing request data or persistence entities. */
public record DocumentHistoryItemResponse(
        Long id,
        Long templateId,
        DocumentStatus status,
        String fileKey,
        Long sizeBytes,
        Integer pages,
        String lastError,
        LocalDateTime createdAt,
        LocalDateTime finishedAt) {

    public static DocumentHistoryItemResponse from(Document document) {
        return new DocumentHistoryItemResponse(
                document.getId(),
                document.getTemplate().getId(),
                document.getStatus(),
                document.getFileKey(),
                document.getSizeBytes(),
                document.getPages(),
                document.getLastError(),
                document.getCreatedAt(),
                document.getFinishedAt());
    }
}
