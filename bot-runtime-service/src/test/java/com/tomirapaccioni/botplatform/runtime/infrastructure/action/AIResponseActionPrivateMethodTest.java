package com.tomirapaccioni.botplatform.runtime.infrastructure.action;

import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests para métodos privados de AIResponseAction usando ReflectionTestUtils.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AIResponseAction - métodos privados")
class AIResponseActionPrivateMethodTest {

    @InjectMocks
    private AIResponseAction aiResponseAction;

    @Test
    @DisplayName("getLastUserMessage retorna último mensaje de usuario")
    void getLastUserMessage_retornaUltimoMensajeUsuario() {
        // Given
        ConversationContext context = ConversationContext.builder()
                .sessionId("s1")
                .botId("b1")
                .userId("u1")
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now())
                .state("active")
                .build();
        context.addMessage(Message.builder().content("Hola").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());
        context.addMessage(Message.builder().content("Respuesta").role(Message.MessageRole.ASSISTANT).timestamp(LocalDateTime.now()).build());
        context.addMessage(Message.builder().content("Segunda pregunta").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());

        // When
        String result = (String) ReflectionTestUtils.invokeMethod(aiResponseAction, "getLastUserMessage", context);

        // Then
        assertThat(result).isEqualTo("Segunda pregunta");
    }

    @Test
    @DisplayName("getLastUserMessage con context null retorna null")
    void getLastUserMessage_contextNull_retornaNull() {
        String result = (String) ReflectionTestUtils.invokeMethod(aiResponseAction, "getLastUserMessage", (Object) null);
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("getLastUserMessage con messages vacío retorna null")
    void getLastUserMessage_messagesVacio_retornaNull() {
        ConversationContext context = ConversationContext.builder()
                .sessionId("s1")
                .botId("b1")
                .userId("u1")
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now())
                .state("active")
                .build();

        String result = (String) ReflectionTestUtils.invokeMethod(aiResponseAction, "getLastUserMessage", context);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("getLastUserMessage ignora mensajes con content vacío")
    void getLastUserMessage_ignoraContentVacio() {
        ConversationContext context = ConversationContext.builder()
                .sessionId("s1")
                .botId("b1")
                .userId("u1")
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now())
                .state("active")
                .build();
        context.addMessage(Message.builder().content("   ").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());
        context.addMessage(Message.builder().content("Último válido").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());

        String result = (String) ReflectionTestUtils.invokeMethod(aiResponseAction, "getLastUserMessage", context);

        assertThat(result).isEqualTo("Último válido");
    }
}
