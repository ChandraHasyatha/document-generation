package com.growfin.document_generation.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.lang.reflect.Method;
import org.springframework.core.MethodParameter;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import com.growfin.document_generation.controller.TemplateController;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class GlobalExceptionHandlerTemplateValidationTest {

    @Test
    void returnsStructuredBadRequestWithoutStackTrace() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        TemplateValidationException exception = new TemplateValidationException(
                "Template data is missing required placeholder(s): customer.name",
                Map.of("placeholders.customer.name", "Required value is missing: customer.name"));

        var response = handler.handleTemplateValidation(exception);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Template data is missing required placeholder(s): customer.name", response.getBody().message());
        assertTrue(response.getBody().fieldErrors().containsKey("placeholders.customer.name"));
    }

    @Test
    void labelsPathVariableBindingErrorsAsPathVariables() throws Exception {
        Method endpoint = TemplateController.class.getMethod("getTemplateById", Long.class);
        MethodParameter parameter = new MethodParameter(endpoint, 0);
        var exception = new MethodArgumentTypeMismatchException(
                "preview", Long.class, "id", parameter, new NumberFormatException("preview"));

        var response = new GlobalExceptionHandler().handleArgumentTypeMismatch(exception);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Invalid value for path variable 'id'", response.getBody().message());
    }
}
