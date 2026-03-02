package com.tomirapaccioni.botplatform.audit.exception;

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
    @DisplayName("handleIllegalArgument - devuelve 400 con mensaje")
    void handleIllegalArgument_returns400WithMessage() {
        // Given
        IllegalArgumentException ex = new IllegalArgumentException("Formato no válido");

        // When
        ResponseEntity<Map<String, String>> result = handler.handleIllegalArgument(ex);

        // Then
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(result.getBody()).containsEntry("error", "Formato no válido");
    }
}
