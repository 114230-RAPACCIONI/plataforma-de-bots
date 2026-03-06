package com.tomirapaccioni.botplatform.runtime.infrastructure.action;

import com.tomirapaccioni.botplatform.runtime.domain.action.ActionResult;
import com.tomirapaccioni.botplatform.runtime.domain.action.params.AIResponseActionParams;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.OpenAIClient;
import com.tomirapaccioni.botplatform.runtime.infrastructure.integration.KnowledgeClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AIResponseAction")
class AIResponseActionTest {

    @Mock
    private OpenAIClient openAIClient;

    @Mock
    private KnowledgeClient knowledgeClient;

    @InjectMocks
    private AIResponseAction aiResponseAction;

    private ConversationContext context;
    private AIResponseActionParams params;

    @BeforeEach
    void setUp() {
        context = ConversationContext.builder()
                .sessionId("session-1")
                .botId("bot-1")
                .userId("user-1")
                .startTime(LocalDateTime.now())
                .lastActivity(LocalDateTime.now())
                .state("active")
                .build();
        params = AIResponseActionParams.builder()
                .systemPrompt("Eres un asistente")
                .temperature(0.7)
                .maxTokens(500)
                .build();
    }

    @Test
    @DisplayName("execute con params incorrectos retorna INVALID_PARAMS")
    void execute_paramsIncorrectos_retornaInvalidParams() {
        ActionResult result = aiResponseAction.execute(context, new com.tomirapaccioni.botplatform.runtime.domain.action.ActionParams() {});

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("INVALID_PARAMS");
        verify(openAIClient, never()).generateResponse(any(), any(), any(), any());
    }

    @Test
    @DisplayName("execute genera respuesta correctamente")
    void execute_exito_retornaRespuesta() {
        when(openAIClient.generateResponse(any(), anyString(), anyDouble(), anyInt()))
                .thenReturn("Respuesta generada");

        ActionResult result = aiResponseAction.execute(context, params);

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("Respuesta generada");
        verify(openAIClient).generateResponse(eq(context), eq("Eres un asistente"), eq(0.7), eq(500));
    }

    @Test
    @DisplayName("execute con RAG habilitado incluye contexto de conocimiento")
    void execute_conRag_incluyeContexto() {
        params = AIResponseActionParams.builder()
                .systemPrompt("Eres un asistente")
                .temperature(0.7)
                .maxTokens(500)
                .ragEnabled(true)
                .ragTopK(5)
                .build();
        when(knowledgeClient.isConfigured()).thenReturn(true);
        when(knowledgeClient.search(eq("bot-1"), anyString(), eq(5))).thenReturn(List.of("Chunk 1", "Chunk 2"));
        when(openAIClient.generateResponse(any(), anyString(), anyDouble(), anyInt()))
                .thenReturn("Respuesta con RAG");
        context.addMessage(Message.builder()
                .content("Pregunta")
                .role(Message.MessageRole.USER)
                .timestamp(LocalDateTime.now())
                .build());

        ActionResult result = aiResponseAction.execute(context, params);

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("Respuesta con RAG");
        verify(openAIClient).generateResponse(eq(context), 
                org.mockito.ArgumentMatchers.contains("Chunk 1"), eq(0.7), eq(500));
    }

    @Test
    @DisplayName("execute cuando OpenAIClient falla retorna AI_GENERATION_ERROR")
    void execute_openAIFalla_retornaError() {
        when(openAIClient.generateResponse(any(), anyString(), anyDouble(), anyInt()))
                .thenThrow(new RuntimeException("API error"));

        ActionResult result = aiResponseAction.execute(context, params);

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("AI_GENERATION_ERROR");
    }

    @Test
    @DisplayName("getActionType retorna AI_RESPONSE")
    void getActionType_retornaAiResponse() {
        assertThat(aiResponseAction.getActionType())
                .isEqualTo(com.tomirapaccioni.botplatform.runtime.domain.action.ActionType.AI_RESPONSE);
    }
}
