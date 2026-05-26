package com.tomirapaccioni.botplatform.botcatalog.config;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static HttpServletRequest mockRequest(String path) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRequestURI()).thenReturn(path);
        return req;
    }

    @Test
    @DisplayName("handleBadRequest - IllegalArgumentException retorna 400")
    void handleBadRequest_returns400() {
        ResponseEntity<ProblemDetail> response = handler.handleBadRequest(
                new IllegalArgumentException("Bad request"), mockRequest("/api/user/bots"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).isEqualTo("Bad request");
    }

    @Test
    @DisplayName("handleForbidden - IllegalStateException retorna 403")
    void handleForbidden_returns403() {
        ResponseEntity<ProblemDetail> response = handler.handleForbidden(
                new IllegalStateException("Limit exceeded"), mockRequest("/api/user/bots"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("handleSecurity - SecurityException retorna 403")
    void handleSecurity_returns403() {
        ResponseEntity<ProblemDetail> response = handler.handleSecurity(
                new SecurityException("No permission"), mockRequest("/api/user/bots"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).isEqualTo("No permission");
    }

    @Test
    @DisplayName("handleGeneric - Exception retorna 500")
    void handleGeneric_returns500() {
        ResponseEntity<ProblemDetail> response = handler.handleGeneric(
                new RuntimeException("Unexpected"), mockRequest("/api/user/bots"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(500);
    }
}
