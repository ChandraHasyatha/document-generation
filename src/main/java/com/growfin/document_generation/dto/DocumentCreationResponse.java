package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;

/** Minimal response for an accepted document generation request. */
public record DocumentCreationResponse(Long id, DocumentStatus status) {

    public static DocumentCreationResponse from(Document document) {
        return new DocumentCreationResponse(document.getId(), document.getStatus());
    }
}
