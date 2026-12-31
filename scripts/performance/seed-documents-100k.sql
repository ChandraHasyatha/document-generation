
-- Repeatable, additive 100,000-row document metadata dataset for performance testing.
-- This script creates/uses only document_generation_perf.
-- It never updates or deletes rows.
-- It inserts no PDF bytes or objects.

CREATE DATABASE IF NOT EXISTS document_generation_perf
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE document_generation_perf;

CREATE TABLE IF NOT EXISTS doc_templates (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL,
    html LONGTEXT NULL,
    css LONGTEXT NULL,
    sample_data LONGTEXT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    current_version_number INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_doc_templates_name UNIQUE (name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS doc_template_versions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    template_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(50) NOT NULL,
    html LONGTEXT NOT NULL,
    css LONGTEXT NOT NULL,
    sample_data LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_template_version_number (template_id, version_number),
    CONSTRAINT fk_template_version_template
        FOREIGN KEY (template_id)
        REFERENCES doc_templates (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS documents (
    id BIGINT NOT NULL AUTO_INCREMENT,
    template_id BIGINT NOT NULL,
    template_version_id BIGINT NULL,
    request_data JSON NOT NULL,
    template_snapshot JSON NULL,
    status VARCHAR(20) NOT NULL,
    file_key VARCHAR(1024) NULL,
    size_bytes BIGINT NULL,
    pages INT NULL,
    last_error TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6) NULL,
    seed_key VARCHAR(64) NULL,
    seed_sequence INT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_documents_performance_seed (seed_key, seed_sequence),
    KEY idx_documents_template_version_id (template_version_id),
    KEY idx_documents_created_at (created_at),
    KEY idx_documents_status_created_at (status, created_at),
    KEY idx_documents_template_created_at (template_id, created_at),
    KEY idx_documents_status_template_created_at
        (status, template_id, created_at),
    CONSTRAINT fk_documents_template
        FOREIGN KEY (template_id) REFERENCES doc_templates (id),
    CONSTRAINT fk_document_template_version
        FOREIGN KEY (template_version_id)
        REFERENCES doc_template_versions (id) ON DELETE RESTRICT,
    CONSTRAINT chk_documents_metadata CHECK
        ((size_bytes IS NULL OR size_bytes >= 0)
         AND (pages IS NULL OR pages > 0))
) ENGINE=InnoDB;

SET @seed_key = 'document-history-100k-v1';
SET @now = UTC_TIMESTAMP(6);

INSERT IGNORE INTO doc_templates
    (name, type, html, css, sample_data, created_at,
     updated_at, current_version_number)
VALUES
    ('Performance Seed Template 1', 'INVOICE',
     '<html><body><p>{{number}}</p></body></html>', '', '{}', @now, @now, 1),
    ('Performance Seed Template 2', 'INVOICE',
     '<html><body><p>{{number}}</p></body></html>', '', '{}', @now, @now, 1),
    ('Performance Seed Template 3', 'INVOICE',
     '<html><body><p>{{number}}</p></body></html>', '', '{}', @now, @now, 1),
    ('Performance Seed Template 4', 'INVOICE',
     '<html><body><p>{{number}}</p></body></html>', '', '{}', @now, @now, 1);

SET @template_1 = (
    SELECT id FROM doc_templates
    WHERE name = 'Performance Seed Template 1'
);
SET @template_2 = (
    SELECT id FROM doc_templates
    WHERE name = 'Performance Seed Template 2'
);
SET @template_3 = (
    SELECT id FROM doc_templates
    WHERE name = 'Performance Seed Template 3'
);
SET @template_4 = (
    SELECT id FROM doc_templates
    WHERE name = 'Performance Seed Template 4'
);

INSERT IGNORE INTO doc_template_versions
    (template_id, version_number, name, type, html, css,
     sample_data, created_at)
SELECT id, 1, name, type, html,
       COALESCE(css, ''), COALESCE(sample_data, '{}'), created_at
FROM doc_templates
WHERE name IN (
    'Performance Seed Template 1',
    'Performance Seed Template 2',
    'Performance Seed Template 3',
    'Performance Seed Template 4'
);

SET @version_1 = (
    SELECT id FROM doc_template_versions
    WHERE template_id = @template_1 AND version_number = 1
);
SET @version_2 = (
    SELECT id FROM doc_template_versions
    WHERE template_id = @template_2 AND version_number = 1
);
SET @version_3 = (
    SELECT id FROM doc_template_versions
    WHERE template_id = @template_3 AND version_number = 1
);
SET @version_4 = (
    SELECT id FROM doc_template_versions
    WHERE template_id = @template_4 AND version_number = 1
);

-- Generate exactly 100,000 sequence values.
-- INSERT IGNORE and the unique seed key make reruns repeatable.

INSERT IGNORE INTO documents
    (template_id, template_version_id, request_data,
     template_snapshot, status, file_key, size_bytes, pages,
     last_error, created_at, finished_at, seed_key, seed_sequence)
SELECT
    seed_rows.template_id,
    seed_rows.template_version_id,

    JSON_OBJECT(
        'performanceDataset', @seed_key,
        'sequence', seed_rows.sequence_number,
        'invoiceNumber',
        CONCAT('PERF-', LPAD(seed_rows.sequence_number, 6, '0')),
        'customer',
        JSON_OBJECT('name',
            CONCAT('Customer ', seed_rows.sequence_number))
    ),

    JSON_OBJECT(
        'templateId', seed_rows.template_id,
        'versionNumber', 1,
        'name', CONCAT(
            'Performance Seed Template ', seed_rows.template_slot
        ),
        'type', 'INVOICE',
        'html', '<html><body><p>{{number}}</p></body></html>',
        'css', '',
        'sampleData', '{}',
        'capturedAt',
        DATE_FORMAT(
            seed_rows.created_at,
            '%Y-%m-%dT%H:%i:%s.%f'
        )
    ),

    seed_rows.status,

    CASE
        WHEN seed_rows.status = 'READY'
        THEN CONCAT(
            'performance-seed/v1/document-',
            seed_rows.sequence_number,
            '.pdf'
        )
        ELSE NULL
    END,

    CASE
        WHEN seed_rows.status = 'READY'
        THEN 12000 + MOD(seed_rows.sequence_number * 37, 900000)
        ELSE NULL
    END,

    CASE
        WHEN seed_rows.status = 'READY'
        THEN 1 + MOD(seed_rows.sequence_number, 12)
        ELSE NULL
    END,

    CASE
        WHEN seed_rows.status = 'FAILED'
        THEN 'Seeded deterministic rendering failure'
        ELSE NULL
    END,

    seed_rows.created_at,

    CASE
        WHEN seed_rows.status IN ('READY', 'FAILED')
        THEN TIMESTAMPADD(MINUTE, 2, seed_rows.created_at)
        ELSE NULL
    END,

    @seed_key,
    seed_rows.sequence_number

FROM (
    SELECT
        sequence_number,

        CASE MOD(FLOOR((sequence_number - 1) / 4), 4)
            WHEN 0 THEN @template_1
            WHEN 1 THEN @template_2
            WHEN 2 THEN @template_3
            ELSE @template_4
        END AS template_id,

        CASE MOD(FLOOR((sequence_number - 1) / 4), 4)
            WHEN 0 THEN @version_1
            WHEN 1 THEN @version_2
            WHEN 2 THEN @version_3
            ELSE @version_4
        END AS template_version_id,

        MOD(FLOOR((sequence_number - 1) / 4), 4) + 1
            AS template_slot,

        CASE MOD(sequence_number, 100)
            WHEN 0 THEN 'READY'
            WHEN 1 THEN 'FAILED'
            WHEN 2 THEN 'QUEUED'
            WHEN 3 THEN 'RENDERING'
            ELSE
                CASE
                    WHEN MOD(sequence_number, 100) < 70
                        THEN 'READY'
                    WHEN MOD(sequence_number, 100) < 85
                        THEN 'FAILED'
                    WHEN MOD(sequence_number, 100) < 95
                        THEN 'QUEUED'
                    ELSE 'RENDERING'
                END
        END AS status,

        TIMESTAMPADD(
            MINUTE,
            -MOD(sequence_number * 53, 525600),
            @now
        ) AS created_at

    FROM (
        SELECT
            1 + d0.d + d1.d * 10 + d2.d * 100
              + d3.d * 1000 + d4.d * 10000
                AS sequence_number

        FROM (
            SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2
            UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6
            UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
        ) d0

        CROSS JOIN (
            SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2
            UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7
            UNION ALL SELECT 8 UNION ALL SELECT 9
        ) d1

        CROSS JOIN (
            SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2
            UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7
            UNION ALL SELECT 8 UNION ALL SELECT 9
        ) d2

        CROSS JOIN (
            SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2
            UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
            UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8
            UNION ALL SELECT 9
        ) d3

        CROSS JOIN (
            SELECT 0 d UNION ALL SELECT 1 UNION ALL SELECT 2
            UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5
            UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8
            UNION ALL SELECT 9
        ) d4
    ) sequence_source
) AS seed_rows;

-- Verify dataset totals.

SELECT
    @seed_key AS dataset_key,
    COUNT(*) AS seeded_document_records,
    SUM(status = 'READY') AS ready_records,
    SUM(status = 'FAILED') AS failed_records,
    SUM(status = 'QUEUED') AS queued_records,
    SUM(status = 'RENDERING') AS rendering_records
FROM documents
WHERE seed_key = @seed_key;
