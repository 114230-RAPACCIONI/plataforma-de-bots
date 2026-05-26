package com.tomirapaccioni.botplatform.runtime.config;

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
    @DisplayName("handleValidation retorna 400 con ProblemDetail")
    void handleValidation_retorna400() {
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        BindingResult bindingResult = mock(BindingResult.class);
        when(ex.getBindingResult()).thenReturn(bindingResult);
        when(bindingResult.getFieldErrors()).thenReturn(
                List.of(new FieldError("request", "message", "no puede estar vacío")));

        ResponseEntity<ProblemDetail> response = handler.handleValidation(ex, mockRequest("/api/bot/message"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(400);
        assertThat(response.getBody().getDetail()).contains("message");
    }

    @Test
    @DisplayName("handleBadRequest retorna 400 para IllegalArgumentException")
    void handleBadRequest_retorna400() {
        IllegalArgumentException ex = new IllegalArgumentException("Dato inválido");

        ResponseEntity<ProblemDetail> response = handler.handleBadRequest(ex, mockRequest("/api/bot/message"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getTitle()).isEqualTo("Bad Request");
        assertThat(response.getBody().getDetail()).isEqualTo("Dato inválido");
    }

    @Test
    @DisplayName("handleConflict retorna 409 para IllegalStateException")
    void handleConflict_retorna409() {
        IllegalStateException ex = new IllegalStateException("Estado inválido");

        ResponseEntity<ProblemDetail> response = handler.handleConflict(ex, mockRequest("/api/bot/message"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(409);
    }

    @Test
    @DisplayName("handleGeneric retorna 500 para Exception")
    void handleGeneric_retorna500() {
        Exception ex = new RuntimeException("Error inesperado");

        ResponseEntity<ProblemDetail> response = handler.handleGeneric(ex, mockRequest("/api/bot/message"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getStatus()).isEqualTo(500);
    }
}
