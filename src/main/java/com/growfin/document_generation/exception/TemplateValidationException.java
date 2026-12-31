package com.growfin.document_generation.exception;

import java.util.Map;

/** A safe, user-facing template validation failure. */
public class TemplateValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public TemplateValidationException(String message, Map<String, String> errors) {
        super(message);
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> getErrors() {
        return errors;
    }
}
