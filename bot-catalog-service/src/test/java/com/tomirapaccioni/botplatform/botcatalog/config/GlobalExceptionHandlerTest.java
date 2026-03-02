package com.tomirapaccioni.botplatform.botcatalog.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("handleBadRequest - IllegalArgumentException retorna 400")
    void handleBadRequest_returns400() {
        ResponseEntity<Map<String, Object>> response = handler.handleBadRequest(
                new IllegalArgumentException("Bad request"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("error", "BAD_REQUEST");
        assertThat(response.getBody()).containsEntry("message", "Bad request");
    }

    @Test
    @DisplayName("handleForbidden - IllegalStateException retorna 403")
    void handleForbidden_returns403() {
        ResponseEntity<Map<String, Object>> response = handler.handleForbidden(
                new IllegalStateException("Limit exceeded"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).containsEntry("error", "FORBIDDEN");
    }

    @Test
    @DisplayName("handleSecurity - SecurityException retorna 403")
    void handleSecurity_returns403() {
        ResponseEntity<Map<String, Object>> response = handler.handleSecurity(
                new SecurityException("No permission"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).containsEntry("error", "FORBIDDEN");
        assertThat(response.getBody()).containsEntry("message", "No permission");
    }

    @Test
    @DisplayName("handleGeneric - Exception retorna 500")
    void handleGeneric_returns500() {
        ResponseEntity<Map<String, Object>> response = handler.handleGeneric(
                new RuntimeException("Unexpected"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsEntry("error", "INTERNAL_ERROR");
    }
}
