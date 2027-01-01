package com.growfin.document_generation.exception;

import java.time.Instant;
import java.util.Map;
import java.util.stream.Collectors;
import com.growfin.document_generation.storage.DocumentStorageException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(TemplateNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(TemplateNotFoundException exception) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), Map.of());
    }

    @ExceptionHandler({DocumentNotFoundException.class, DocumentFileNotFoundException.class})
    public ResponseEntity<ApiError> handleDocumentNotFound(RuntimeException exception) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DocumentTemplateSnapshotNotFoundException.class)
    public ResponseEntity<ApiError> handleMissingTemplateSnapshot(DocumentTemplateSnapshotNotFoundException exception) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DocumentNotReadyException.class)
    public ResponseEntity<ApiError> handleDocumentNotReady(DocumentNotReadyException exception) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DocumentStorageException.class)
    public ResponseEntity<ApiError> handleDocumentStorageFailure(DocumentStorageException exception) {
        return response(HttpStatus.SERVICE_UNAVAILABLE, "Document storage is unavailable", Map.of());
    }

    @ExceptionHandler(DocumentQueueException.class)
    public ResponseEntity<ApiError> handleDocumentQueueFailure(DocumentQueueException exception) {
        return response(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DuplicateTemplateNameException.class)
    public ResponseEntity<ApiError> handleDuplicateName(DuplicateTemplateNameException exception) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(DuplicateUsernameException.class)
    public ResponseEntity<ApiError> handleDuplicateUsername(DuplicateUsernameException exception) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(UserDeletionNotAllowedException.class)
    public ResponseEntity<ApiError> handleUserDeletionNotAllowed(UserDeletionNotAllowedException exception) {
        return response(HttpStatus.CONFLICT, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(UserNotFoundException exception) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(InvalidTemplateDataException.class)
    public ResponseEntity<ApiError> handleInvalidTemplateData(InvalidTemplateDataException exception) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(TemplateValidationException.class)
    public ResponseEntity<ApiError> handleTemplateValidation(TemplateValidationException exception) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), exception.getErrors());
    }

    @ExceptionHandler(InvalidTemplateException.class)
    public ResponseEntity<ApiError> handleInvalidTemplate(InvalidTemplateException exception) {
        return response(HttpStatus.UNPROCESSABLE_ENTITY, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(PdfRenderingException.class)
    public ResponseEntity<ApiError> handlePdfRendering(PdfRenderingException exception) {
        return response(HttpStatus.INTERNAL_SERVER_ERROR, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> fieldErrors = exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField, error -> {
                    String message = error.getDefaultMessage();
                    return message == null ? "Invalid value" : message;
                }, (first, second) -> first));
        return response(HttpStatus.BAD_REQUEST, "Request validation failed", fieldErrors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableRequest(HttpMessageNotReadableException exception) {
        return response(HttpStatus.BAD_REQUEST, "Request body is malformed or contains an unsupported value", Map.of());
    }

    @ExceptionHandler(InvalidDocumentQueryException.class)
    public ResponseEntity<ApiError> handleInvalidDocumentQuery(InvalidDocumentQueryException exception) {
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleArgumentTypeMismatch(MethodArgumentTypeMismatchException exception) {
        String parameter = exception.getName();
        String parameterKind = exception.getParameter() != null
                && exception.getParameter().hasParameterAnnotation(PathVariable.class)
                        ? "path variable"
                        : exception.getParameter() != null
                                        && exception.getParameter().hasParameterAnnotation(RequestParam.class)
                                ? "query parameter"
                                : "request parameter";
        return response(HttpStatus.BAD_REQUEST,
                "Invalid value for " + parameterKind + " '" + parameter + "'",
                Map.of(parameter, "Value is not valid"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(DataIntegrityViolationException exception) {
        return response(HttpStatus.CONFLICT, "The request conflicts with existing template data", Map.of());
    }

    private ResponseEntity<ApiError> response(HttpStatus status, String message, Map<String, String> fieldErrors) {
        ApiError body = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message, fieldErrors);
        return ResponseEntity.status(status).body(body);
    }
}
