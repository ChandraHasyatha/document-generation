package com.growfin.document_generation.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Check;
import org.hibernate.type.SqlTypes;

/** A document generation request and its eventual output metadata. */
@Entity
@Table(name = "documents", indexes = {
        @jakarta.persistence.Index(name = "idx_documents_template_version_id", columnList = "template_version_id"),
        @jakarta.persistence.Index(name = "idx_documents_created_at", columnList = "created_at"),
        @jakarta.persistence.Index(name = "idx_documents_status_created_at", columnList = "status, created_at"),
        @jakarta.persistence.Index(name = "idx_documents_template_created_at", columnList = "template_id, created_at"),
        @jakarta.persistence.Index(
                name = "idx_documents_status_template_created_at", columnList = "status, template_id, created_at")
})
@Check(constraints = "(size_bytes IS NULL OR size_bytes >= 0) AND (pages IS NULL OR pages > 0)")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private DocTemplate template;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_version_id", foreignKey = @ForeignKey(name = "fk_document_template_version"))
    private DocTemplateVersion templateVersion;

    @NotNull
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "request_data", nullable = false, columnDefinition = "json")
    private Map<String, Object> requestData;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "template_snapshot", columnDefinition = "json")
    private Map<String, Object> templateSnapshot;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DocumentStatus status = DocumentStatus.QUEUED;

    @Size(max = 1024)
    @Column(name = "file_key", length = 1024)
    private String fileKey;

    @PositiveOrZero
    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Positive
    private Integer pages;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    @NotNull
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    public Document() {
        // Required by JPA.
    }

    public Document(DocTemplate template, Map<String, Object> requestData) {
        this.template = template;
        this.requestData = requestData;
        this.status = DocumentStatus.QUEUED;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = DocumentStatus.QUEUED;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public DocTemplate getTemplate() {
        return template;
    }

    public void setTemplate(DocTemplate template) {
        this.template = template;
    }

    public DocTemplateVersion getTemplateVersion() {
        return templateVersion;
    }

    public void setTemplateVersion(DocTemplateVersion templateVersion) {
        this.templateVersion = templateVersion;
    }

    public Map<String, Object> getRequestData() {
        return requestData;
    }

    public void setRequestData(Map<String, Object> requestData) {
        this.requestData = requestData;
    }

    public Map<String, Object> getTemplateSnapshot() {
        return templateSnapshot;
    }

    public void setTemplateSnapshot(Map<String, Object> templateSnapshot) {
        this.templateSnapshot = templateSnapshot;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public void setStatus(DocumentStatus status) {
        this.status = status;
    }

    public String getFileKey() {
        return fileKey;
    }

    public void setFileKey(String fileKey) {
        this.fileKey = fileKey;
    }

    public Long getSizeBytes() {
        return sizeBytes;
    }

    public void setSizeBytes(Long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    public Integer getPages() {
        return pages;
    }

    public void setPages(Integer pages) {
        this.pages = pages;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }
}
