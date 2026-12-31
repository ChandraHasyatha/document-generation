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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Immutable content snapshot of a template at one version number. */
@Entity
@Immutable
@Table(name = "doc_template_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_template_version_number", columnNames = {"template_id", "version_number"})
})
public class DocTemplateVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "template_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_template_version_template"))
    private DocTemplate template;

    @Column(name = "version_number", nullable = false, updatable = false)
    private Integer versionNumber;

    @Column(nullable = false, updatable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 50)
    private TemplateType type;

    @Column(nullable = false, updatable = false, columnDefinition = "LONGTEXT")
    private String html;

    @Column(nullable = false, updatable = false, columnDefinition = "LONGTEXT")
    private String css;

    @Column(name = "sample_data", nullable = false, updatable = false, columnDefinition = "LONGTEXT")
    private String sampleData;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected DocTemplateVersion() {
        // Required by JPA. Content fields intentionally have no setters.
    }

    public DocTemplateVersion(
            DocTemplate template,
            Integer versionNumber,
            String name,
            TemplateType type,
            String html,
            String css,
            String sampleData) {
        this.template = template;
        this.versionNumber = versionNumber;
        this.name = name;
        this.type = type;
        this.html = html;
        this.css = css;
        this.sampleData = sampleData;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    protected void setCreationTimeIfMissing() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public DocTemplate getTemplate() { return template; }
    public Integer getVersionNumber() { return versionNumber; }
    public String getName() { return name; }
    public TemplateType getType() { return type; }
    public String getHtml() { return html; }
    public String getCss() { return css; }
    public String getSampleData() { return sampleData; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
