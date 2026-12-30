package com.growfin.document_generation.storage;

/** Indicates that a document storage operation failed. */
public class DocumentStorageException extends RuntimeException {

    public DocumentStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
