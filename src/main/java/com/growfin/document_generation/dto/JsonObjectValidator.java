package com.growfin.document_generation.dto;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class JsonObjectValidator implements ConstraintValidator<ValidJsonObject, String> {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true; // @NotBlank reports missing input.
        }
        try {
            JsonNode json = objectMapper.readTree(value);
            return json != null && json.isObject();
        } catch (JacksonException exception) {
            return false;
        }
    }
}
