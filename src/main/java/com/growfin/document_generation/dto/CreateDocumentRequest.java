package com.growfin.document_generation.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Map;

/** Input for creating an asynchronous document generation request. */
public record CreateDocumentRequest(
        @NotNull(message = "templateId is required")
        @Positive(message = "templateId must be a positive value")
        Long templateId,
        @NotEmpty(message = "data must be a non-empty JSON object")
        Map<String, Object> data) {
}
