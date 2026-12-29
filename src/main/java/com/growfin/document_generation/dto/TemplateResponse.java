package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.TemplateType;
import java.time.LocalDateTime;

public record TemplateResponse(
        Long id,
        String name,
        TemplateType type,
        String html,
        String css,
        String sampleData,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static TemplateResponse from(DocTemplate template) {
        return new TemplateResponse(
                template.getId(),
                template.getName(),
                template.getType(),
                template.getHtml(),
                template.getCss(),
                template.getSampleData(),
                template.getCreatedAt(),
                template.getUpdatedAt());
    }
}
