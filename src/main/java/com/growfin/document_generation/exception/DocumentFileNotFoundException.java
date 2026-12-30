package com.growfin.document_generation.exception;

public class DocumentFileNotFoundException extends RuntimeException {

    public DocumentFileNotFoundException(Long id) {
        super("PDF file for document " + id + " was not found in storage");
    }
}
