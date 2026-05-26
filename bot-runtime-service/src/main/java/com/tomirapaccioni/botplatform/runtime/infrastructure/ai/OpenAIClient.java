package com.tomirapaccioni.botplatform.runtime.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.config.OpenAIConfig;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.IntentDetectionDTO;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.OpenAIChatRequest;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.OpenAIChatResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Cliente OpenAI con resiliencia:
 * - CircuitBreaker "openai": abre si OpenAI esta degradado, evita cascading failures.
 * - Retry "openai": reintenta en errores transitorios (5xx, IO, timeouts).
 *   NO reintenta en errores 4xx (config/cuota/auth) — esos son problemas del request.
 */
@Slf4j
@Component
public class OpenAIClient {

    private static final String CIRCUIT_BREAKER_NAME = "openai";
    private static final String RETRY_NAME = "openai";

    private final OpenAIConfig openAIConfig;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public OpenAIClient(OpenAIConfig openAIConfig,
                        RestTemplate restTemplate,
                        ObjectMapper objectMapper,
                        CircuitBreakerRegistry circuitBreakerRegistry,
                        RetryRegistry retryRegistry) {
        this.openAIConfig = openAIConfig;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        this.retry = retryRegistry.retry(RETRY_NAME);
    }

    /**
     * Decora un supplier con Retry + CircuitBreaker.
     * Orden: Retry envuelve el CircuitBreaker (cada attempt cuenta como una llamada al CB).
     * Si el CB esta abierto, no se reintenta.
     */
    private <T> T withResilience(Supplier<T> supplier) {
        Supplier<T> wrapped = CircuitBreaker.decorateSupplier(circuitBreaker, supplier);
        wrapped = Retry.decorateSupplier(retry, wrapped);
        return wrapped.get();
    }

    public String generateResponse(ConversationContext context, String systemPrompt, Double temperature, Integer maxTokens) {
        if (!openAIConfig.isValid()) throw new IllegalStateException("Configuración de OpenAI inválida");
        List<Map<String, String>> messages = buildMessageHistory(context.getMessages());
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            Map<String, String> systemMessage = new HashMap<>();
            systemMessage.put("role", "system");
            systemMessage.put("content", systemPrompt);
            messages.add(0, systemMessage);
        }
        OpenAIChatRequest request = OpenAIChatRequest.builder()
                .model(openAIConfig.getModel())
                .messages(messages)
                .temperature(temperature != null ? temperature : openAIConfig.getTemperature())
                .maxTokens(maxTokens != null ? maxTokens : openAIConfig.getMaxTokens())
                .stream(false)
                .build();
        try {
            OpenAIChatResponse chatResponse = withResilience(() -> callOpenAI(request));
            if (chatResponse == null || chatResponse.getChoices() == null || chatResponse.getChoices().isEmpty())
                throw new RuntimeException("Respuesta vacía de OpenAI");
            return chatResponse.getChoices().get(0).getMessage().getContent();
        } catch (Exception e) {
            log.error("Error al generar respuesta con IA (cb={}, retry exhausted={}): {}",
                    circuitBreaker.getState(), e.getMessage(), e.getMessage());
            throw new RuntimeException("Error al generar respuesta con IA: " + e.getMessage(), e);
        }
    }

    public IntentDetectionDTO detectIntent(String message, ConversationContext context) {
        if (!openAIConfig.isValid()) throw new IllegalStateException("Configuración de OpenAI inválida");
        String intentPrompt = buildIntentDetectionPrompt(message, context);
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> systemMsg = new HashMap<>();
        systemMsg.put("role", "system");
        systemMsg.put("content", "Eres un asistente experto en detectar intenciones. Responde SOLO con un JSON: {\"intentName\": \"NOMBRE\", \"confidence\": 0.0-1.0, \"description\": \"...\", \"entities\": {}}.");
        messages.add(systemMsg);
        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", intentPrompt);
        messages.add(userMsg);
        OpenAIChatRequest request = OpenAIChatRequest.builder()
                .model(openAIConfig.getModel())
                .messages(messages)
                .temperature(0.3)
                .maxTokens(200)
                .stream(false)
                .build();
        try {
            OpenAIChatResponse chatResponse = withResilience(() -> callOpenAI(request));
            if (chatResponse == null || chatResponse.getChoices() == null || chatResponse.getChoices().isEmpty())
                throw new RuntimeException("Respuesta vacía de OpenAI");
            return parseIntentDetectionResponse(chatResponse.getChoices().get(0).getMessage().getContent());
        } catch (Exception e) {
            log.warn("Error al detectar intención (cb={}): {}", circuitBreaker.getState(), e.getMessage());
            return IntentDetectionDTO.builder()
                    .intentName("GENERAL_QUERY")
                    .confidence(0.5)
                    .description("No se pudo detectar intención")
                    .detectionMethod("AI")
                    .entitiesJson("{}")
                    .build();
        }
    }

    /**
     * Llamada HTTP a OpenAI. Errores 4xx se propagan SIN reintento via HttpClientErrorException
     * configurado como excepcion ignorada en retry (ver application.properties).
     */
    private OpenAIChatResponse callOpenAI(OpenAIChatRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(openAIConfig.getApiKey());
        ResponseEntity<OpenAIChatResponse> response = restTemplate.exchange(
                openAIConfig.getBaseUrl() + "/chat/completions",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                OpenAIChatResponse.class);
        return response.getBody();
    }

    private String buildIntentDetectionPrompt(String message, ConversationContext context) {
        StringBuilder prompt = new StringBuilder("Analiza este mensaje y detecta su intención:\n\nMensaje: ").append(message);
        if (context != null && context.getMessages() != null && !context.getMessages().isEmpty()) {
            prompt.append("\n\nContexto:\n");
            for (Message msg : context.getLastMessages(3))
                prompt.append("- ").append(msg.getRole()).append(": ").append(msg.getContent()).append("\n");
        }
        prompt.append("\n\nResponde con el JSON de intención.");
        return prompt.toString();
    }

    @SuppressWarnings("unchecked")
    private IntentDetectionDTO parseIntentDetectionResponse(String jsonResponse) {
        try {
            String cleanJson = jsonResponse.trim();
            if (cleanJson.startsWith("```json")) cleanJson = cleanJson.substring(7);
            if (cleanJson.startsWith("```")) cleanJson = cleanJson.substring(3);
            if (cleanJson.endsWith("```")) cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
            cleanJson = cleanJson.trim();
            Map<String, Object> parsed = objectMapper.readValue(cleanJson, Map.class);
            return IntentDetectionDTO.builder()
                    .intentName((String) parsed.getOrDefault("intentName", "GENERAL_QUERY"))
                    .confidence(((Number) parsed.getOrDefault("confidence", 0.8)).doubleValue())
                    .description((String) parsed.getOrDefault("description", ""))
                    .detectionMethod("AI")
                    .entitiesJson(objectMapper.writeValueAsString(parsed.getOrDefault("entities", Map.of())))
                    .build();
        } catch (Exception e) {
            log.warn("Error parseando intención: {}", e.getMessage());
            return IntentDetectionDTO.builder()
                    .intentName("GENERAL_QUERY")
                    .confidence(0.5)
                    .description("Error al parsear")
                    .detectionMethod("AI")
                    .entitiesJson("{}")
                    .build();
        }
    }

    private List<Map<String, String>> buildMessageHistory(List<Message> messages) {
        if (messages == null || messages.isEmpty()) return new ArrayList<>();
        List<Map<String, String>> openAIMessages = new ArrayList<>();
        for (Message message : messages) {
            Map<String, String> m = new HashMap<>();
            String role = switch (message.getRole()) {
                case USER -> "user";
                case ASSISTANT -> "assistant";
                case SYSTEM -> "system";
                // AGENT (operador humano) se mapea a "assistant" para que el LLM lo
                // interprete como respuesta del lado del bot (no es del usuario final).
                case AGENT -> "assistant";
            };
            m.put("role", role);
            m.put("content", message.getContent() != null ? message.getContent() : "");
            openAIMessages.add(m);
        }
        return openAIMessages;
    }
}
