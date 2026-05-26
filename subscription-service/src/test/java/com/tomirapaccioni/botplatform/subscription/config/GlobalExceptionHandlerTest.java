package com.tomirapaccioni.botplatform.subscription.config;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** RFC 7807 Problem Details: type, title, status, detail, instance, correlationId. */
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static HttpServletRequest mockRequest(String path) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRequestURI()).thenReturn(path);
        return req;
    }

    @Test
    @DisplayName("Given IllegalArgumentException When handleBadRequest Then ProblemDetail with status 400 and detail")
    void handleBadRequest_returnsProblemDetail() {
        ResponseEntity<ProblemDetail> response = handler.handleBadRequest(
                new IllegalArgumentException("Invalid plan"), mockRequest("/api/subscriptions/current"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ProblemDetail body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getStatus()).isEqualTo(400);
        assertThat(body.getTitle()).isEqualTo("Bad Request");
        assertThat(body.getDetail()).isEqualTo("Invalid plan");
        assertThat(body.getInstance()).isNotNull();
        assertThat(body.getInstance().toString()).isEqualTo("/api/subscriptions/current");
    }

    @Test
    @DisplayName("Given IllegalStateException When handleConflict Then ProblemDetail with status 409")
    void handleConflict_returnsProblemDetail() {
        ResponseEntity<ProblemDetail> response = handler.handleConflict(
                new IllegalStateException("Already cancelled"), mockRequest("/api/subscriptions/cancel"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ProblemDetail body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getStatus()).isEqualTo(409);
        assertThat(body.getInstance().toString()).isEqualTo("/api/subscriptions/cancel");
    }

    @Test
    @DisplayName("Given Exception When handleGeneric Then ProblemDetail with status 500")
    void handleGeneric_returnsProblemDetail() {
        ResponseEntity<ProblemDetail> response = handler.handleGeneric(
                new RuntimeException("Unexpected"), mockRequest("/api/subscriptions/usage"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        ProblemDetail body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getStatus()).isEqualTo(500);
        assertThat(body.getDetail()).isEqualTo("Error interno del servidor");
    }
}
