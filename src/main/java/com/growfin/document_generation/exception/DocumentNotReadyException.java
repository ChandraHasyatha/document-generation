package com.growfin.document_generation.exception;

import com.growfin.document_generation.entity.DocumentStatus;

public class DocumentNotReadyException extends RuntimeException {

    public DocumentNotReadyException(Long id, DocumentStatus status) {
        super("PDF for document " + id + " is not available while its status is " + status);
    }
}
