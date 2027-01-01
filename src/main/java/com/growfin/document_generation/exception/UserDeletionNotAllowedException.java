package com.growfin.document_generation.exception;

public class UserDeletionNotAllowedException extends RuntimeException {
    public UserDeletionNotAllowedException(String message) {
        super(message);
    }
}
