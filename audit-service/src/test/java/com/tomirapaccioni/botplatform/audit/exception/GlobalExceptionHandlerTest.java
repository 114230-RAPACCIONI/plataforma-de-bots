package com.tomirapaccioni.botplatform.audit.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("handleIllegalArgument - devuelve 400 con code y message")
    void handleIllegalArgument_returns400WithCodeAndMessage() {
        IllegalArgumentException ex = new IllegalArgumentException("Formato no válido");
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/audit/events");

        ResponseEntity<Map<String, Object>> result = handler.handleIllegalArgument(ex, request);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.getBody()).containsEntry("code", "BAD_REQUEST");
        assertThat(result.getBody()).containsEntry("message", "Formato no válido");
        assertThat(result.getBody()).containsKey("timestamp");
        assertThat(result.getBody()).containsEntry("path", "/api/audit/events");
    }

    @Test
    @DisplayName("handleIllegalState - devuelve 409")
    void handleIllegalState_returns409() {
        IllegalStateException ex = new IllegalStateException("Conflict");
        ResponseEntity<Map<String, Object>> result = handler.handleIllegalState(ex, null);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(result.getBody()).containsEntry("code", "CONFLICT");
    }

    @Test
    @DisplayName("handleSecurity - devuelve 403")
    void handleSecurity_returns403() {
        SecurityException ex = new SecurityException("Forbidden");
        ResponseEntity<Map<String, Object>> result = handler.handleSecurity(ex, null);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(result.getBody()).containsEntry("code", "FORBIDDEN");
    }

    @Test
    @DisplayName("handleGeneric - devuelve 500")
    void handleGeneric_returns500() {
        ResponseEntity<Map<String, Object>> result = handler.handleGeneric(new RuntimeException("Unexpected"), null);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(result.getBody()).containsEntry("code", "INTERNAL_ERROR");
    }
}
