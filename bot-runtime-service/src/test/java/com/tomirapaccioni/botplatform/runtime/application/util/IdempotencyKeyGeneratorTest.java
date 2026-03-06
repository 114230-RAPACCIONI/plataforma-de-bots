package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("IdempotencyKeyGenerator")
class IdempotencyKeyGeneratorTest {

    @Test
    @DisplayName("generate con requestId retorna requestId")
    void generate_conRequestId_retornaRequestId() {
        // Given
        BotRequestDTO request = BotRequestDTO.builder()
                .requestId("req-123")
                .sessionId("session-1")
                .message("Hola")
                .build();

        // When
        String key = IdempotencyKeyGenerator.generate(request, "session-1");

        // Then
        assertThat(key).isEqualTo("req-123");
    }

    @Test
    @DisplayName("generate sin requestId genera clave con sessionId y hash")
    void generate_sinRequestId_generaClaveConHash() {
        // Given
        BotRequestDTO request = BotRequestDTO.builder()
                .sessionId("session-1")
                .message("Hola")
                .build();

        // When
        String key = IdempotencyKeyGenerator.generate(request, "session-1");

        // Then
        assertThat(key).startsWith("session-1-");
        assertThat(key).matches("session-1-[a-f0-9]+");
    }

    @Test
    @DisplayName("generate con requestId vacío usa sessionId y hash")
    void generate_conRequestIdVacio_usaSessionIdYHash() {
        // Given
        BotRequestDTO request = BotRequestDTO.builder()
                .requestId("   ")
                .sessionId("session-1")
                .message("Hola")
                .build();

        // When
        String key = IdempotencyKeyGenerator.generate(request, "session-1");

        // Then
        assertThat(key).startsWith("session-1-");
    }

    @Test
    @DisplayName("generate sin sessionId ni message retorna null")
    void generate_sinSessionIdNiMessage_retornaNull() {
        // Given
        BotRequestDTO request = BotRequestDTO.builder()
                .sessionId(null)
                .message(null)
                .build();

        // When
        String key = IdempotencyKeyGenerator.generate(request, null);

        // Then
        assertThat(key).isNull();
    }
}
