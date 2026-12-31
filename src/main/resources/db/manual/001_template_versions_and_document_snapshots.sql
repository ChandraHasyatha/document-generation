-- MySQL 8 manual schema/data migration for immutable template versions.
-- Safe to rerun: columns, indexes, constraints and version 1 rows are checked before insertion.
-- Keep this script aligned with Hibernate's current ddl-auto=update model.

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'doc_templates'
       AND column_name = 'current_version_number') = 0,
    'ALTER TABLE doc_templates ADD COLUMN current_version_number INTEGER NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE version_column_stmt FROM @ddl;
EXECUTE version_column_stmt;
DEALLOCATE PREPARE version_column_stmt;

CREATE TABLE IF NOT EXISTS doc_template_versions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    template_id BIGINT NOT NULL,
    version_number INTEGER NOT NULL,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL,
    html LONGTEXT NOT NULL,
    css LONGTEXT NOT NULL,
    sample_data LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_template_version_number (template_id, version_number),
    CONSTRAINT fk_template_version_template
        FOREIGN KEY (template_id) REFERENCES doc_templates (id) ON DELETE CASCADE
) ENGINE=InnoDB;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND column_name = 'template_version_id') = 0,
    'ALTER TABLE documents ADD COLUMN template_version_id BIGINT NULL',
    'SELECT 1');
PREPARE document_version_column_stmt FROM @ddl;
EXECUTE document_version_column_stmt;
DEALLOCATE PREPARE document_version_column_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND column_name = 'template_snapshot') = 0,
    'ALTER TABLE documents ADD COLUMN template_snapshot JSON NULL',
    'SELECT 1');
PREPARE document_snapshot_column_stmt FROM @ddl;
EXECUTE document_snapshot_column_stmt;
DEALLOCATE PREPARE document_snapshot_column_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND index_name = 'idx_documents_template_version_id') = 0,
    'ALTER TABLE documents ADD INDEX idx_documents_template_version_id (template_version_id)',
    'SELECT 1');
PREPARE document_version_index_stmt FROM @ddl;
EXECUTE document_version_index_stmt;
DEALLOCATE PREPARE document_version_index_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.table_constraints
     WHERE constraint_schema = DATABASE() AND table_name = 'documents'
       AND constraint_name = 'fk_document_template_version') = 0,
    'ALTER TABLE documents ADD CONSTRAINT fk_document_template_version FOREIGN KEY (template_version_id) REFERENCES doc_template_versions (id) ON DELETE RESTRICT',
    'SELECT 1');
PREPARE document_version_fk_stmt FROM @ddl;
EXECUTE document_version_fk_stmt;
DEALLOCATE PREPARE document_version_fk_stmt;

-- Existing templates become version 1 without changing their current content.
INSERT INTO doc_template_versions (template_id, version_number, name, type, html, css, sample_data, created_at)
SELECT t.id, 1, t.name, t.type, COALESCE(t.html, ''), COALESCE(t.css, ''),
       COALESCE(t.sample_data, '{}'), COALESCE(t.created_at, CURRENT_TIMESTAMP(6))
FROM doc_templates t
LEFT JOIN doc_template_versions v ON v.template_id = t.id AND v.version_number = 1
WHERE v.id IS NULL;

UPDATE doc_templates t
SET current_version_number = (
    SELECT MAX(v.version_number) FROM doc_template_versions v WHERE v.template_id = t.id
)
WHERE t.current_version_number = 0
   OR NOT EXISTS (
       SELECT 1 FROM doc_template_versions v
       WHERE v.template_id = t.id AND v.version_number = t.current_version_number
   );

-- Existing documents retain their request JSON and receive a copy of the template state
-- present when this migration is run. New documents snapshot the selected version at creation.
UPDATE documents d
JOIN doc_templates t ON t.id = d.template_id
JOIN doc_template_versions v
  ON v.template_id = t.id AND v.version_number = t.current_version_number
SET d.template_version_id = COALESCE(d.template_version_id, v.id),
    d.template_snapshot = COALESCE(d.template_snapshot, JSON_OBJECT(
        'templateId', t.id,
        'versionNumber', v.version_number,
        'name', v.name,
        'type', v.type,
        'html', v.html,
        'css', v.css,
        'sampleData', v.sample_data,
        'capturedAt', DATE_FORMAT(CURRENT_TIMESTAMP(6), '%Y-%m-%dT%H:%i:%s.%f')
    ));
