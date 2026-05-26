package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.intent.Intent;
import com.tomirapaccioni.botplatform.runtime.domain.intent.IntentResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BotResponseBuilder")
class BotResponseBuilderTest {

    @Test
    @DisplayName("success construye respuesta exitosa correctamente")
    void success_construyeRespuestaCorrecta() {
        // Given
        ConversationContext context = ConversationContext.builder()
                .sessionId("session-123")
                .build();
        ActionResult actionResult = ActionResult.success("Hola").build();
        Intent intent = Intent.builder().name("GREETING").build();
        IntentResult intentResult = IntentResult.success(intent, "AI");

        // When
        BotResponseDTO response = BotResponseBuilder.success(context, actionResult, intentResult);

        // Then
        assertThat(response.getSuccess()).isTrue();
        assertThat(response.getMessage()).isEqualTo("Hola");
        assertThat(response.getSessionId()).isEqualTo("session-123");
        assertThat(response.getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("error construye respuesta de error correctamente")
    void error_construyeRespuestaCorrecta() {
        // When
        BotResponseDTO response = BotResponseBuilder.error("session-1", "Error de prueba", "TEST_ERROR");

        // Then
        assertThat(response.getSuccess()).isFalse();
        assertThat(response.getMessage()).isEqualTo("Error de prueba");
        assertThat(response.getErrorMessage()).isEqualTo("Error de prueba");
        assertThat(response.getErrorCode()).isEqualTo("TEST_ERROR");
        assertThat(response.getSessionId()).isEqualTo("session-1");
        assertThat(response.getTimestamp()).isNotNull();
    }
}
