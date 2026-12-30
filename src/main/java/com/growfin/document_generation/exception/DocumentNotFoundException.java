package com.growfin.document_generation.exception;

public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(Long id) {
        super("Document with ID " + id + " was not found");
    }
}
