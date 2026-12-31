package com.growfin.document_generation.dto;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class JsonObjectValidatorTest {
    private final JsonObjectValidator validator = new JsonObjectValidator();

    @Test
    void acceptsNullAndBlankForNotBlankConstraintToHandle() {
        assertTrue(validator.isValid(null, null));
        assertTrue(validator.isValid("  ", null));
    }

    @Test
    void acceptsOnlyWellFormedJsonObjects() {
        assertTrue(validator.isValid("{\"name\":\"Ada\"}", null));
        assertFalse(validator.isValid("[]", null));
        assertFalse(validator.isValid("null", null));
        assertFalse(validator.isValid("{bad", null));
    }
}
