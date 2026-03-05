package com.tomirapaccioni.botplatform.subscription.config;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Given/When/Then tests for GlobalExceptionHandler.
 * Ensures standard error body: code, message, timestamp, path, error (backward compatibility).
 */
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("Given IllegalArgumentException When handleBadRequest Then response has code, message, timestamp, path, error")
    void handleBadRequest_returnsStandardErrorBody() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/subscriptions/current");

        ResponseEntity<Map<String, Object>> response = handler.handleBadRequest(
                new IllegalArgumentException("Invalid plan"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("code")).isEqualTo("BAD_REQUEST");
        assertThat(body.get("message")).isEqualTo("Invalid plan");
        assertThat(body.get("timestamp")).isNotNull();
        assertThat(body.get("path")).isEqualTo("/api/subscriptions/current");
        assertThat(body.get("error")).isEqualTo("BAD_REQUEST");
    }

    @Test
    @DisplayName("Given IllegalStateException When handleConflict Then response has code CONFLICT and path")
    void handleConflict_returnsStandardErrorBody() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/subscriptions/cancel");

        ResponseEntity<Map<String, Object>> response = handler.handleConflict(
                new IllegalStateException("Already cancelled"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("code")).isEqualTo("CONFLICT");
        assertThat(body.get("path")).isEqualTo("/api/subscriptions/cancel");
        assertThat(body.get("error")).isEqualTo("CONFLICT");
    }

    @Test
    @DisplayName("Given Exception When handleGeneric Then response has code INTERNAL_ERROR and path")
    void handleGeneric_returnsStandardErrorBody() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/subscriptions/usage");

        ResponseEntity<Map<String, Object>> response = handler.handleGeneric(
                new RuntimeException("Unexpected"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("code")).isEqualTo("INTERNAL_ERROR");
        assertThat(body.get("message")).isEqualTo("Error interno del servidor");
        assertThat(body.get("path")).isEqualTo("/api/subscriptions/usage");
        assertThat(body.get("error")).isEqualTo("INTERNAL_ERROR");
    }
}
