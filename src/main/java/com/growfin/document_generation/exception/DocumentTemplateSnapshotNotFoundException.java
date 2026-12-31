package com.growfin.document_generation.exception;

public class DocumentTemplateSnapshotNotFoundException extends RuntimeException {

    public DocumentTemplateSnapshotNotFoundException(Long documentId) {
        super("Template snapshot is not available for document " + documentId);
    }
}
