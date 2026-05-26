package com.tomirapaccioni.botplatform.identity.config;

import com.tomirapaccioni.botplatform.identity.application.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static HttpServletRequest mockRequest(String path) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRequestURI()).thenReturn(path);
        return req;
    }

    @Test
    void handleUnauthorized_returns401() {
        ResponseEntity<ProblemDetail> response = handler.handleUnauthorized(
                new UnauthorizedException("Invalid token"), mockRequest("/api/auth/login"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(401);
        assertThat(response.getBody().getTitle()).isEqualTo("Unauthorized");
    }

    @Test
    void handleBadRequest_returns400() {
        ResponseEntity<ProblemDetail> response = handler.handleBadRequest(
                new IllegalArgumentException("Invalid input"), mockRequest("/api/auth/register"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
    }

    @Test
    void handleConflict_returns409() {
        ResponseEntity<ProblemDetail> response = handler.handleConflict(
                new IllegalStateException("Conflict"), mockRequest("/api/user"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    void handleForbidden_returns403() {
        ResponseEntity<ProblemDetail> response = handler.handleForbidden(
                new SecurityException("Forbidden"), mockRequest("/api/user"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(403);
    }

    @Test
    void handleGeneric_returns500() {
        ResponseEntity<ProblemDetail> response = handler.handleGeneric(
                new RuntimeException("Unexpected"), mockRequest("/api/auth/login"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(500);
    }
}
