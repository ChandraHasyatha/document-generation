package com.growfin.document_generation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

/** Unsaved template content supplied only for an on-demand PDF preview. */
public record DraftTemplatePreviewRequest(
        @NotBlank(message = "HTML content is required") String html,
        @NotNull(message = "CSS content is required; use an empty string when no CSS is needed") String css,
        @NotNull(message = "Sample data is required") JsonNode data) {
}
