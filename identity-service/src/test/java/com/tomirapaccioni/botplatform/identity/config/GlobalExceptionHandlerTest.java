package com.tomirapaccioni.botplatform.identity.config;

import com.tomirapaccioni.botplatform.identity.application.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleUnauthorized_returns401() {
        ResponseEntity<Map<String, Object>> response = handler.handleUnauthorized(
                new UnauthorizedException("Invalid token"), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).containsEntry("error", "UNAUTHORIZED");
        assertThat(response.getBody()).containsEntry("code", "UNAUTHORIZED");
        assertThat(response.getBody()).containsKey("message");
        assertThat(response.getBody()).containsKey("timestamp");
    }

    @Test
    void handleBadRequest_returns400() {
        ResponseEntity<Map<String, Object>> response = handler.handleBadRequest(
                new IllegalArgumentException("Invalid input"), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("error", "BAD_REQUEST");
    }

    @Test
    void handleConflict_returns409() {
        ResponseEntity<Map<String, Object>> response = handler.handleConflict(
                new IllegalStateException("Conflict"), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).containsEntry("error", "CONFLICT");
    }

    @Test
    void handleForbidden_returns403() {
        ResponseEntity<Map<String, Object>> response = handler.handleForbidden(
                new SecurityException("Forbidden"), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).containsEntry("error", "FORBIDDEN");
    }

    @Test
    void handleGeneric_returns500() {
        ResponseEntity<Map<String, Object>> response = handler.handleGeneric(
                new RuntimeException("Unexpected"), null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsEntry("error", "INTERNAL_ERROR");
    }
}
