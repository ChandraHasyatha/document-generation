package com.growfin.document_generation.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class TemplateEntityLifecycleTest {
    @Test
    void createsAndUpdatesTemplateTimestamps() throws InterruptedException {
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<p/>", "", "{}");
        template.onCreate();
        assertNotNull(template.getCreatedAt());
        assertEquals(template.getCreatedAt(), template.getUpdatedAt());
        LocalDateTime createdAt = template.getCreatedAt();
        Thread.sleep(1);
        template.onUpdate();
        assertEquals(createdAt, template.getCreatedAt());
        assertTrue(template.getUpdatedAt().isAfter(createdAt));
        template.setId(2L); template.setName("Updated"); template.setType(TemplateType.CERTIFICATE);
        template.setHtml("<html/>"); template.setCss("body{}"); template.setSampleData("{}");
        template.setCurrentVersionNumber(4);
        template.setCreatedAt(createdAt);
        template.setUpdatedAt(createdAt);
        assertEquals(2L, template.getId()); assertEquals("Updated", template.getName());
        assertEquals(TemplateType.CERTIFICATE, template.getType()); assertEquals("<html/>", template.getHtml());
        assertEquals("body{}", template.getCss()); assertEquals("{}", template.getSampleData());
        assertEquals(4, template.getCurrentVersionNumber());
        assertEquals(createdAt, template.getCreatedAt());
        assertEquals(createdAt, template.getUpdatedAt());
    }

    @Test
    void templateVersionPreservesCreationTimestampAndProvidesSnapshotAccessors() {
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<p/>", "", "{}");
        DocTemplateVersion version = new DocTemplateVersion(template, 2, "Invoice", TemplateType.INVOICE, "<h1/>", "x{}", "{\"x\":1}");
        LocalDateTime capturedAt = version.getCreatedAt();
        version.setCreationTimeIfMissing();
        assertEquals(capturedAt, version.getCreatedAt());
        try {
            var idField = DocTemplateVersion.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(version, 9L); // JPA assigns generated identifiers through the field.
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not model the JPA-assigned identifier", exception);
        }
        assertEquals(9L, version.getId());
        try {
            var createdAtField = DocTemplateVersion.class.getDeclaredField("createdAt");
            createdAtField.setAccessible(true);
            createdAtField.set(version, null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not model an uninitialized persisted timestamp", exception);
        }
        version.setCreationTimeIfMissing();
        assertNotNull(version.getCreatedAt());
        assertSame(template, version.getTemplate()); assertEquals(2, version.getVersionNumber());
        assertEquals("Invoice", version.getName()); assertEquals(TemplateType.INVOICE, version.getType());
        assertEquals("<h1/>", version.getHtml()); assertEquals("x{}", version.getCss());
        assertEquals("{\"x\":1}", version.getSampleData());
    }
}
