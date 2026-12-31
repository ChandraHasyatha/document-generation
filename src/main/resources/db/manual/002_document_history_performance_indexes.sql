-- MySQL 8 additive migration for document history filtering and newest-first pagination.
-- Safe to rerun; each index is added only when its name is absent.

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND index_name = 'idx_documents_created_at') = 0,
    'ALTER TABLE documents ADD INDEX idx_documents_created_at (created_at)',
    'SELECT 1');
PREPARE document_created_index_stmt FROM @ddl;
EXECUTE document_created_index_stmt;
DEALLOCATE PREPARE document_created_index_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND index_name = 'idx_documents_status_created_at') = 0,
    'ALTER TABLE documents ADD INDEX idx_documents_status_created_at (status, created_at)',
    'SELECT 1');
PREPARE document_status_created_index_stmt FROM @ddl;
EXECUTE document_status_created_index_stmt;
DEALLOCATE PREPARE document_status_created_index_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND index_name = 'idx_documents_template_created_at') = 0,
    'ALTER TABLE documents ADD INDEX idx_documents_template_created_at (template_id, created_at)',
    'SELECT 1');
PREPARE document_template_created_index_stmt FROM @ddl;
EXECUTE document_template_created_index_stmt;
DEALLOCATE PREPARE document_template_created_index_stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = 'documents'
       AND index_name = 'idx_documents_status_template_created_at') = 0,
    'ALTER TABLE documents ADD INDEX idx_documents_status_template_created_at (status, template_id, created_at)',
    'SELECT 1');
PREPARE document_combined_history_index_stmt FROM @ddl;
EXECUTE document_combined_history_index_stmt;
DEALLOCATE PREPARE document_combined_history_index_stmt;
