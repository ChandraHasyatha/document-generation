package com.growfin.document_generation.dto;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.growfin.document_generation.entity.TemplateType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TemplateRequestValidationTest {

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
    void acceptsValidTemplateAndJsonObjectSampleData() {
        TemplateRequest request = new TemplateRequest(
                "Invoice", TemplateType.INVOICE, "<html/>", "", "{\"number\":\"INV-1\"}");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsInvalidJsonAndMissingRequiredFields() {
        TemplateRequest request = new TemplateRequest(" ", null, " ", null, "not-json");

        assertTrue(validator.validate(request).size() >= 5);
    }

    @Test
    void rejectsJsonArrayAsSampleData() {
        TemplateRequest request = new TemplateRequest("Invoice", TemplateType.INVOICE, "<html/>", "", "[]");

        assertTrue(validator.validate(request).stream()
                .anyMatch(error -> error.getPropertyPath().toString().equals("sampleData")));
    }
}
