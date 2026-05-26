package com.tomirapaccioni.botplatform.notification.config;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;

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
    @DisplayName("handleValidation - MethodArgumentNotValidException retorna 400")
    void handleValidation_returns400() {
        BindingResult bindingResult = mock(BindingResult.class);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(
                new FieldError("request", "to", "must not be blank"),
                new FieldError("request", "name", "must not be blank")
        ));
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(null, bindingResult);

        ResponseEntity<ProblemDetail> response = handler.handleValidation(ex, mockRequest("/api/notify"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).contains("to");
        assertThat(response.getBody().getDetail()).contains("name");
    }

    @Test
    @DisplayName("handleBadRequest - IllegalArgumentException retorna 400")
    void handleBadRequest_returns400() {
        ResponseEntity<ProblemDetail> response = handler.handleBadRequest(
                new IllegalArgumentException("Invalid email format"), mockRequest("/api/notify"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).isEqualTo("Invalid email format");
    }

    @Test
    @DisplayName("handleBadRequest - message null usa string vacío")
    void handleBadRequest_nullMessage_usesEmptyString() {
        ResponseEntity<ProblemDetail> response = handler.handleBadRequest(
                new IllegalArgumentException(), mockRequest("/api/notify"));

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).isEmpty();
    }

    @Test
    @DisplayName("handleGeneric - Exception retorna 500")
    void handleGeneric_returns500() {
        ResponseEntity<ProblemDetail> response = handler.handleGeneric(
                new RuntimeException("Unexpected error"), mockRequest("/api/notify"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).isEqualTo("Error interno del servidor");
    }
}
