package com.growfin.document_generation.exception;

public class DuplicateTemplateNameException extends RuntimeException {
    public DuplicateTemplateNameException(String name) {
        super("A template named '" + name + "' already exists");
    }
}
