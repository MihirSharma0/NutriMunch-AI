package com.nutrition.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Centralized exception handler producing a consistent JSON error envelope
 * while preserving the top-level {@code message} field expected by existing clients.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(
            ResponseStatusException ex, HttpServletRequest request) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        int code = ex.getStatusCode().value();
        String reason = status != null ? status.getReasonPhrase() : "Error";
        String message = ex.getReason() != null && !ex.getReason().isBlank() ? ex.getReason() : reason;
        return ResponseEntity.status(code).body(buildBody(code, reason, message, request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(err ->
                fieldErrors.putIfAbsent(err.getField(),
                        err.getDefaultMessage() != null ? err.getDefaultMessage() : "Invalid value"));
        String message = fieldErrors.values().stream().findFirst().orElse("Validation failed");
        Map<String, Object> body = buildBody(HttpStatus.BAD_REQUEST.value(), "Bad Request", message, request);
        body.put("errors", fieldErrors);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableBody(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.debug("Malformed request body on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return ResponseEntity.badRequest()
                .body(buildBody(HttpStatus.BAD_REQUEST.value(), "Bad Request",
                        "Malformed JSON request body.", request));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(
            IllegalArgumentException ex, HttpServletRequest request) {
        String message = ex.getMessage() != null && !ex.getMessage().isBlank() ? ex.getMessage() : "Invalid request";
        return ResponseEntity.badRequest()
                .body(buildBody(HttpStatus.BAD_REQUEST.value(), "Bad Request", message, request));
    }

    @ExceptionHandler(LowBalanceException.class)
    public ResponseEntity<Map<String, Object>> handleLowBalance(
            LowBalanceException ex, HttpServletRequest request) {
        Map<String, Object> body = buildBody(HttpStatus.BAD_REQUEST.value(), "Bad Request", ex.getMessage(), request);
        body.put("statusCode", HttpStatus.BAD_REQUEST.value());
        body.put("status", "LOW_BALANCE");
        body.put("currentBalance", ex.getCurrentBalance());
        body.put("requiredAmount", ex.getRequiredAmount());
        body.put("deficit", ex.getDeficit());
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(buildBody(HttpStatus.FORBIDDEN.value(), "Forbidden", "Access denied.", request));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpected(
            Exception ex, HttpServletRequest request) {
        log.error("Unhandled error on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(buildBody(HttpStatus.INTERNAL_SERVER_ERROR.value(), "Internal Server Error",
                        "An unexpected internal error occurred. Please try again later.", request));
    }

    private Map<String, Object> buildBody(int status, String error, String message, HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", status);
        body.put("error", error);
        body.put("message", message);
        body.put("path", request.getRequestURI());
        return body;
    }
}
