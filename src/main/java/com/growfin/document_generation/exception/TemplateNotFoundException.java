package com.growfin.document_generation.exception;

public class TemplateNotFoundException extends RuntimeException {
    public TemplateNotFoundException(Long id) {
        super("Template with ID " + id + " was not found");
    }
}
