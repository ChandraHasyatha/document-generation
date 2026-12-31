package com.growfin.document_generation.exception;

import static org.junit.jupiter.api.Assertions.*;

import com.growfin.document_generation.controller.TemplateController;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.storage.DocumentStorageException;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

class GlobalExceptionHandlerCoverageTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test void mapsDomainFailuresToTheirExpectedStatuses() {
        assertEquals(HttpStatus.NOT_FOUND, handler.handleNotFound(new TemplateNotFoundException(3L)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, handler.handleDocumentNotFound(new DocumentNotFoundException(3L)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, handler.handleDocumentNotFound(new DocumentFileNotFoundException(3L)).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, handler.handleMissingTemplateSnapshot(new DocumentTemplateSnapshotNotFoundException(3L)).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, handler.handleDocumentNotReady(new DocumentNotReadyException(3L, DocumentStatus.QUEUED)).getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, handler.handleDocumentStorageFailure(new DocumentStorageException("unsafe detail", new RuntimeException())).getStatusCode());
        assertEquals("Document storage is unavailable", handler.handleDocumentStorageFailure(new DocumentStorageException("secret", new RuntimeException())).getBody().message());
        DocumentQueueException queueFailure = new DocumentQueueException(3L, new RuntimeException(), false);
        assertEquals(3L, queueFailure.getDocumentId());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, handler.handleDocumentQueueFailure(queueFailure).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, handler.handleDuplicateName(new DuplicateTemplateNameException("Invoice")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleInvalidTemplateData(new InvalidTemplateDataException("bad json")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleTemplateValidation(new TemplateValidationException("invalid", Map.of("html", "bad"))).getStatusCode());
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, handler.handleInvalidTemplate(new InvalidTemplateException("invalid XHTML")).getStatusCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, handler.handlePdfRendering(new PdfRenderingException("render failed")).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleInvalidDocumentQuery(new InvalidDocumentQueryException("bad range")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, handler.handleDataIntegrityViolation(new DataIntegrityViolationException("duplicate")).getStatusCode());
    }

    @Test void reportsFieldValidationAndMalformedRequestErrors() throws Exception {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
        binding.addError(new FieldError("request", "name", "required"));
        binding.addError(new FieldError("request", "type", null));
        binding.addError(new FieldError("request", "name", "second message"));
        Method method = TemplateController.class.getMethod("getTemplateById", Long.class);
        var invalid = new MethodArgumentNotValidException(new MethodParameter(method, 0), binding);
        var response = handler.handleValidation(invalid);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("required", response.getBody().fieldErrors().get("name"));
        assertEquals("Invalid value", response.getBody().fieldErrors().get("type"));
        assertEquals(HttpStatus.BAD_REQUEST, handler.handleUnreadableRequest(new HttpMessageNotReadableException("bad json", null)).getStatusCode());
    }

    @Test void describesQueryAndUnannotatedTypeMismatchesClearly() throws Exception {
        Method method = TemplateController.class.getMethod("getTemplateById", Long.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        var pathMismatch = new MethodArgumentTypeMismatchException("x", Long.class, "id", parameter, null);
        assertEquals("Invalid value for path variable 'id'", handler.handleArgumentTypeMismatch(pathMismatch).getBody().message());
        MethodParameter noBindingAnnotation = new MethodParameter(TemplateController.class.getMethod("getAllTemplates"), -1);
        var fallback = new MethodArgumentTypeMismatchException("x", Long.class, "arg", noBindingAnnotation, null);
        assertEquals("Invalid value for request parameter 'arg'", handler.handleArgumentTypeMismatch(fallback).getBody().message());
    }
}
