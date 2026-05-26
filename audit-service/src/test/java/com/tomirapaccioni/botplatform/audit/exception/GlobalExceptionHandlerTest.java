package com.tomirapaccioni.botplatform.audit.exception;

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
    @DisplayName("handleIllegalArgument - devuelve 400 con ProblemDetail")
    void handleIllegalArgument_returns400WithProblemDetail() {
        IllegalArgumentException ex = new IllegalArgumentException("Formato no válido");

        ResponseEntity<ProblemDetail> result = handler.handleIllegalArgument(ex, mockRequest("/api/audit/events"));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().getStatus()).isEqualTo(400);
        assertThat(result.getBody().getDetail()).isEqualTo("Formato no válido");
        assertThat(result.getBody().getInstance().toString()).isEqualTo("/api/audit/events");
    }

    @Test
    @DisplayName("handleIllegalState - devuelve 409")
    void handleIllegalState_returns409() {
        IllegalStateException ex = new IllegalStateException("Conflict");
        ResponseEntity<ProblemDetail> result = handler.handleIllegalState(ex, mockRequest("/api/audit"));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    @DisplayName("handleSecurity - devuelve 403")
    void handleSecurity_returns403() {
        SecurityException ex = new SecurityException("Forbidden");
        ResponseEntity<ProblemDetail> result = handler.handleSecurity(ex, mockRequest("/api/audit"));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().getStatus()).isEqualTo(403);
    }

    @Test
    @DisplayName("handleGeneric - devuelve 500")
    void handleGeneric_returns500() {
        ResponseEntity<ProblemDetail> result = handler.handleGeneric(new RuntimeException("Unexpected"), mockRequest("/api/audit"));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().getStatus()).isEqualTo(500);
    }
}
