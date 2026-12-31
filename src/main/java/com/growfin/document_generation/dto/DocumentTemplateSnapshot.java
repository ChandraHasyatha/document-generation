package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.DocTemplateVersion;
import com.growfin.document_generation.entity.TemplateType;
import java.time.LocalDateTime;
import java.util.Map;

/** Copy of the exact immutable template version captured for a document request. */
public record DocumentTemplateSnapshot(
        Long templateId,
        Integer versionNumber,
        String name,
        TemplateType type,
        String html,
        String css,
        String sampleData,
        LocalDateTime capturedAt) {

    public static DocumentTemplateSnapshot capture(DocTemplateVersion version) {
        return new DocumentTemplateSnapshot(
                version.getTemplate().getId(),
                version.getVersionNumber(),
                version.getName(),
                version.getType(),
                version.getHtml(),
                version.getCss(),
                version.getSampleData(),
                LocalDateTime.now());
    }

    public Map<String, Object> toMap() {
        return Map.of(
                "templateId", templateId,
                "versionNumber", versionNumber,
                "name", name,
                "type", type.name(),
                "html", html,
                "css", css,
                "sampleData", sampleData,
                "capturedAt", capturedAt.toString());
    }

    public static DocumentTemplateSnapshot fromMap(Map<String, Object> snapshot) {
        return new DocumentTemplateSnapshot(
                ((Number) snapshot.get("templateId")).longValue(),
                ((Number) snapshot.get("versionNumber")).intValue(),
                (String) snapshot.get("name"),
                TemplateType.valueOf((String) snapshot.get("type")),
                (String) snapshot.get("html"),
                (String) snapshot.get("css"),
                (String) snapshot.get("sampleData"),
                LocalDateTime.parse((String) snapshot.get("capturedAt")));
    }
}
