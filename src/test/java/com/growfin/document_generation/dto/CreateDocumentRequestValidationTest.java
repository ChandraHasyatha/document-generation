package com.growfin.document_generation.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CreateDocumentRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void acceptsPositiveTemplateIdWithNonEmptyObjectData() {
        assertTrue(validator.validate(new CreateDocumentRequest(5L, Map.of("number", "INV-5"))).isEmpty());
    }

    @Test
    void rejectsMissingOrNonPositiveTemplateIdAndEmptyData() {
        assertFalse(validator.validate(new CreateDocumentRequest(null, Map.of("number", "INV-5"))).isEmpty());
        assertFalse(validator.validate(new CreateDocumentRequest(0L, Map.of("number", "INV-5"))).isEmpty());
        assertFalse(validator.validate(new CreateDocumentRequest(5L, Map.of())).isEmpty());
    }
}
