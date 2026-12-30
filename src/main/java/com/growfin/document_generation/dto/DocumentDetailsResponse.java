package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonInclude;

/** Public document lifecycle and output metadata. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DocumentDetailsResponse(
        Long id,
        Long templateId,
        DocumentStatus status,
        LocalDateTime createdAt,
        LocalDateTime finishedAt,
        Long sizeBytes,
        Integer pages,
        String lastError) {

    public static DocumentDetailsResponse from(Document document) {
        return new DocumentDetailsResponse(
                document.getId(),
                document.getTemplate().getId(),
                document.getStatus(),
                document.getCreatedAt(),
                document.getFinishedAt(),
                document.getSizeBytes(),
                document.getPages(),
                document.getLastError());
    }
}
