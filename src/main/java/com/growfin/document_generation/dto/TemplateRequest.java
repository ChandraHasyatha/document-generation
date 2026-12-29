package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.TemplateType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TemplateRequest(
        @NotBlank(message = "Template name is required")
        @Size(max = 255, message = "Template name must be at most 255 characters")
        String name,

        @NotNull(message = "Template type is required")
        TemplateType type,

        @NotBlank(message = "HTML content is required")
        String html,

        @NotNull(message = "CSS content is required; use an empty string when no CSS is needed")
        String css,

        @NotBlank(message = "Sample data is required")
        @ValidJsonObject
        String sampleData) {
}
