package com.growfin.document_generation.storage;

/** Indicates that a valid document object key does not exist in the configured storage. */
public class DocumentObjectNotFoundException extends DocumentStorageException {

    public DocumentObjectNotFoundException(String fileKey, Throwable cause) {
        super("Document object was not found: " + fileKey, cause);
    }
}
