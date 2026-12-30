package com.growfin.document_generation.exception;

public class InvalidTemplateDataException extends RuntimeException {
    public InvalidTemplateDataException(String message) {
        super(message);
    }

    public InvalidTemplateDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
