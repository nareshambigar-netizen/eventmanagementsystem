package com.eventmanagement.system.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatusCode;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatusException(
            ResponseStatusException exception) {
        HttpStatusCode status = exception.getStatusCode();
        return ResponseEntity.status(status).body(
                Map.of("message", exception.getReason() == null
                        ? "Request failed" : exception.getReason()));
    }

    @ExceptionHandler(AiProviderException.class)
    public ResponseEntity<Map<String, String>> handleAiProviderException(
            AiProviderException exception) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(
                Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDeniedException(
            AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                Map.of("message", exception.getMessage() == null
                        ? "Access denied" : exception.getMessage()));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleRuntimeException(
            RuntimeException exception) {

        String message = exception.getMessage();

        HttpStatus status = HttpStatus.BAD_REQUEST;

        if (message != null && (message.contains("already registered")
                || message.contains("already exists")
                || message.contains("cannot be deleted"))) {
            status = HttpStatus.CONFLICT;
        } else if (message != null && message.toLowerCase().contains("not found")) {
            status = HttpStatus.NOT_FOUND;
        }

        return ResponseEntity.status(status).body(
                Map.of("message", message == null
                        ? "Request failed" : message)
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDataIntegrityViolation(DataIntegrityViolationException exception) {
        String detail = exception.getMostSpecificCause() != null ? exception.getMostSpecificCause().getMessage() : "";
        if (detail != null && detail.toLowerCase().contains("duplicate")) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    Map.of("message", "A record with these unique details already exists."));
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                Map.of("message", "Could not save this record due to a data constraint. Please check your input and try again."));
    }
}
