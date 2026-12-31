package com.growfin.document_generation.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DocumentEntityLifecycleTest {
    @Test
    void initializesCreatedAtAndQueuedStatusOnlyWhenMissing() {
        Document document = new Document();
        document.onCreate();
        assertNotNull(document.getCreatedAt());
        assertEquals(DocumentStatus.QUEUED, document.getStatus());

        LocalDateTime savedAt = LocalDateTime.of(2025, 1, 1, 0, 0);
        document.setCreatedAt(savedAt);
        document.setStatus(DocumentStatus.READY);
        document.onCreate();
        assertEquals(savedAt, document.getCreatedAt());
        assertEquals(DocumentStatus.READY, document.getStatus());
        document.setStatus(null);
        document.onCreate();
        assertEquals(DocumentStatus.QUEUED, document.getStatus());
    }

    @Test
    void exposesAllDocumentFieldsAndRelationships() {
        DocTemplate template = new DocTemplate("Test", TemplateType.INVOICE, "<p/>", "", "{}");
        DocTemplateVersion version = new DocTemplateVersion(template, 1, "Test", TemplateType.INVOICE, "<p/>", "", "{}");
        Document document = new Document(template, Map.of("number", "1"));
        LocalDateTime timestamp = LocalDateTime.of(2025, 1, 1, 0, 0);
        document.setId(8L); document.setTemplateVersion(version); document.setTemplateSnapshot(Map.of("html", "<p/>"));
        document.setFileKey("documents/8.pdf"); document.setSizeBytes(100L); document.setPages(1);
        document.setLastError("error"); document.setCreatedAt(timestamp); document.setFinishedAt(timestamp);
        DocTemplate replacement = new DocTemplate("Replacement", TemplateType.CERTIFICATE, "<p/>", "", "{}");
        document.setTemplate(replacement);
        document.setRequestData(Map.of("number", "2"));
        assertEquals(8L, document.getId());
        assertSame(replacement, document.getTemplate());
        assertSame(version, document.getTemplateVersion()); assertEquals(Map.of("html", "<p/>"), document.getTemplateSnapshot());
        assertEquals(Map.of("number", "2"), document.getRequestData()); assertEquals("documents/8.pdf", document.getFileKey());
        assertEquals(100L, document.getSizeBytes()); assertEquals(1, document.getPages());
        assertEquals("error", document.getLastError()); assertEquals(timestamp, document.getCreatedAt());
        assertEquals(timestamp, document.getFinishedAt());
    }

    @Test
    void declaresIndexesForDocumentHistoryFiltersAndOrdering() {
        var indexes = Document.class.getAnnotation(jakarta.persistence.Table.class).indexes();
        assertTrue(Arrays.stream(indexes).anyMatch(index -> index.name().equals("idx_documents_created_at")
                && index.columnList().equals("created_at")));
        assertTrue(Arrays.stream(indexes).anyMatch(index -> index.name().equals("idx_documents_status_created_at")
                && index.columnList().equals("status, created_at")));
        assertTrue(Arrays.stream(indexes).anyMatch(index -> index.name().equals("idx_documents_template_created_at")
                && index.columnList().equals("template_id, created_at")));
        assertTrue(Arrays.stream(indexes).anyMatch(index -> index.name().equals("idx_documents_status_template_created_at")
                && index.columnList().equals("status, template_id, created_at")));
    }
}
