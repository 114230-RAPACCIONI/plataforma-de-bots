package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SessionIdGenerator")
class SessionIdGeneratorTest {

    @Test
    @DisplayName("generate crea sessionId con formato correcto")
    void generate_creaSessionIdConFormatoCorrecto() {
        // Given
        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .build();

        // When
        String sessionId = SessionIdGenerator.generate(request);

        // Then
        assertThat(sessionId).startsWith("session-bot-1-user-1-");
        assertThat(sessionId).matches("session-bot-1-user-1-\\d+");
    }

    @Test
    @DisplayName("generate produce IDs únicos en llamadas consecutivas")
    void generate_produceIdsUnicos() throws InterruptedException {
        // Given
        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .build();

        // When (separar en distinto milisegundo para evitar colisión con currentTimeMillis())
        String id1 = SessionIdGenerator.generate(request);
        Thread.sleep(2);
        String id2 = SessionIdGenerator.generate(request);

        // Then
        assertThat(id1).isNotEqualTo(id2);
    }
}
