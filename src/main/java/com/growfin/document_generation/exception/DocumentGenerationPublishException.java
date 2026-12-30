package com.growfin.document_generation.exception;

import java.util.UUID;

public class DocumentGenerationPublishException extends RuntimeException {

    public DocumentGenerationPublishException(UUID documentId, Throwable cause) {
        super("Failed to publish document generation message for document " + documentId, cause);
    }
}
