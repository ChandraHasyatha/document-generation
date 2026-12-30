package com.growfin.document_generation.dto;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record DocumentGenerationMessage(
        UUID documentId, Long templateId, Instant requestedAt, Map<String, String> metadata) {

    public DocumentGenerationMessage {
        Objects.requireNonNull(documentId, "documentId is required");
        if (templateId == null || templateId <= 0) {
            throw new IllegalArgumentException("templateId must be a positive value");
        }
        Objects.requireNonNull(requestedAt, "requestedAt is required");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }
}
