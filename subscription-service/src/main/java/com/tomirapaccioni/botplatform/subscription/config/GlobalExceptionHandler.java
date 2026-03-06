package com.tomirapaccioni.botplatform.subscription.config;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

/**
 * Standard error responses: code, message, timestamp, path, and error (for backward compatibility).
 * Aligns with ERROR_HANDLING.md and PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleBadRequest(IllegalArgumentException e, HttpServletRequest request) {
        log.warn("Bad request: {}", e.getMessage());
        return ResponseEntity.badRequest().body(standardErrorBody("BAD_REQUEST", e.getMessage(), request));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, Object>> handleConflict(IllegalStateException e, HttpServletRequest request) {
        log.warn("Conflict: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(standardErrorBody("CONFLICT", e.getMessage(), request));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneric(Exception e, HttpServletRequest request) {
        log.error("Unhandled error", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(standardErrorBody("INTERNAL_ERROR", "Error interno del servidor", request));
    }

    private static Map<String, Object> standardErrorBody(String code, String message, HttpServletRequest request) {
        String path = request != null ? request.getRequestURI() : "";
        return Map.of(
                "code", code != null ? code : "ERROR",
                "message", message != null ? message : "",
                "timestamp", Instant.now().toString(),
                "path", path != null ? path : "",
                "error", code != null ? code : "ERROR"
        );
    }
}
