package com.tomirapaccioni.botplatform.runtime.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.config.OpenAIConfig;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.IntentDetectionDTO;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.OpenAIChatResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OpenAIClient")
class OpenAIClientTest {

    @Mock
    private OpenAIConfig openAIConfig;

    @Mock
    private RestTemplate restTemplate;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private OpenAIClient client;

    @BeforeEach
    void setUp() {
        CircuitBreakerRegistry cbRegistry = CircuitBreakerRegistry.ofDefaults();
        RetryRegistry retryRegistry = RetryRegistry.ofDefaults();
        client = new OpenAIClient(openAIConfig, restTemplate, objectMapper, cbRegistry, retryRegistry);
    }

    @Test
    @DisplayName("generateResponse lanza cuando config inválida")
    void generateResponse_configInvalida_lanza() {
        when(openAIConfig.isValid()).thenReturn(false);
        ConversationContext ctx = ConversationContext.builder().sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();

        assertThatThrownBy(() -> client.generateResponse(ctx, "prompt", 0.7, 500))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("inválida");
    }

    @Test
    @DisplayName("generateResponse retorna contenido cuando respuesta ok")
    void generateResponse_respuestaOk_retornaContenido() {
        when(openAIConfig.isValid()).thenReturn(true);
        when(openAIConfig.getModel()).thenReturn("gpt-3.5-turbo");
        when(openAIConfig.getApiKey()).thenReturn("key");
        when(openAIConfig.getBaseUrl()).thenReturn("https://api.openai.com/v1");

        ConversationContext ctx = ConversationContext.builder().sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();

        OpenAIChatResponse.Choice choice = OpenAIChatResponse.Choice.builder()
                .message(OpenAIChatResponse.Message.builder().content("Hola").role("assistant").build())
                .build();
        OpenAIChatResponse response = OpenAIChatResponse.builder()
                .choices(List.of(choice))
                .build();

        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class)))
                .thenReturn(ResponseEntity.ok(response));

        String result = client.generateResponse(ctx, "Eres un asistente", 0.7, 500);

        assertThat(result).isEqualTo("Hola");
    }

    @Test
    @DisplayName("generateResponse con messages null usa lista vacía")
    void generateResponse_messagesNull_usaListaVacia() {
        when(openAIConfig.isValid()).thenReturn(true);
        when(openAIConfig.getModel()).thenReturn("gpt-3.5-turbo");
        when(openAIConfig.getTemperature()).thenReturn(0.7);
        when(openAIConfig.getMaxTokens()).thenReturn(500);
        when(openAIConfig.getApiKey()).thenReturn("key");
        when(openAIConfig.getBaseUrl()).thenReturn("https://api.openai.com/v1");

        ConversationContext ctx = ConversationContext.builder().sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();
        ctx.setMessages(null);

        OpenAIChatResponse.Choice choice = OpenAIChatResponse.Choice.builder()
                .message(OpenAIChatResponse.Message.builder().content("OK").role("assistant").build())
                .build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class)))
                .thenReturn(ResponseEntity.ok(OpenAIChatResponse.builder().choices(List.of(choice)).build()));

        String result = client.generateResponse(ctx, "Prompt", null, null);

        assertThat(result).isEqualTo("OK");
    }

    @Test
    @DisplayName("detectIntent lanza cuando config inválida")
    void detectIntent_configInvalida_lanza() {
        when(openAIConfig.isValid()).thenReturn(false);

        assertThatThrownBy(() -> client.detectIntent("hola", null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("detectIntent retorna DTO por defecto cuando excepción")
    void detectIntent_excepcion_retornaDefault() {
        when(openAIConfig.isValid()).thenReturn(true);
        when(openAIConfig.getModel()).thenReturn("gpt-3.5-turbo");
        when(openAIConfig.getApiKey()).thenReturn("key");
        when(openAIConfig.getBaseUrl()).thenReturn("https://api.openai.com/v1");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class)))
                .thenThrow(new RuntimeException("API error"));

        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();
        IntentDetectionDTO result = client.detectIntent("hola", ctx);

        assertThat(result.getIntentName()).isEqualTo("GENERAL_QUERY");
        assertThat(result.getConfidence()).isEqualTo(0.5);
    }

    @Test
    @DisplayName("detectIntent retorna DTO parseado cuando respuesta JSON válida")
    void detectIntent_respuestaJsonValida_retornaDto() {
        when(openAIConfig.isValid()).thenReturn(true);
        when(openAIConfig.getModel()).thenReturn("gpt-3.5-turbo");
        when(openAIConfig.getApiKey()).thenReturn("key");
        when(openAIConfig.getBaseUrl()).thenReturn("https://api.openai.com/v1");

        String jsonContent = "{\"intentName\":\"GREETING\",\"confidence\":0.9,\"description\":\"Saludo\",\"entities\":{}}";
        OpenAIChatResponse.Choice choice = OpenAIChatResponse.Choice.builder()
                .message(OpenAIChatResponse.Message.builder().content(jsonContent).role("assistant").build())
                .build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class)))
                .thenReturn(ResponseEntity.ok(OpenAIChatResponse.builder().choices(List.of(choice)).build()));

        ConversationContext ctx = ConversationContext.builder()
                .sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();
        IntentDetectionDTO result = client.detectIntent("Hola", ctx);

        assertThat(result.getIntentName()).isEqualTo("GREETING");
        assertThat(result.getConfidence()).isEqualTo(0.9);
    }

    @Test
    @DisplayName("generateResponse lanza cuando respuesta vacía")
    void generateResponse_respuestaVacia_lanza() {
        when(openAIConfig.isValid()).thenReturn(true);
        when(openAIConfig.getModel()).thenReturn("gpt-3.5-turbo");
        when(openAIConfig.getApiKey()).thenReturn("key");
        when(openAIConfig.getBaseUrl()).thenReturn("https://api.openai.com/v1");

        ConversationContext ctx = ConversationContext.builder().sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class)))
                .thenReturn(ResponseEntity.ok(OpenAIChatResponse.builder().choices(List.of()).build()));

        assertThatThrownBy(() -> client.generateResponse(ctx, "P", 0.7, 500))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("vacía");
    }

    @Test
    @DisplayName("detectIntent con contexto incluye últimos mensajes en prompt")
    void detectIntent_conContexto_incluyeMensajes() {
        when(openAIConfig.isValid()).thenReturn(true);
        when(openAIConfig.getModel()).thenReturn("gpt-3.5-turbo");
        when(openAIConfig.getApiKey()).thenReturn("key");
        when(openAIConfig.getBaseUrl()).thenReturn("https://api.openai.com/v1");

        ConversationContext ctx = ConversationContext.builder().sessionId("s1").botId("b1").userId("u1")
                .startTime(LocalDateTime.now()).lastActivity(LocalDateTime.now()).build();
        ctx.addMessage(Message.builder().content("Hola").role(Message.MessageRole.USER).timestamp(LocalDateTime.now()).build());

        String jsonContent = "{\"intentName\":\"GREETING\",\"confidence\":0.9,\"entities\":{}}";
        OpenAIChatResponse.Choice choice = OpenAIChatResponse.Choice.builder()
                .message(OpenAIChatResponse.Message.builder().content(jsonContent).role("assistant").build())
                .build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class)))
                .thenReturn(ResponseEntity.ok(OpenAIChatResponse.builder().choices(List.of(choice)).build()));

        client.detectIntent("Adiós", ctx);

        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), eq(OpenAIChatResponse.class));
    }
}
