package com.tomirapaccioni.botplatform.runtime.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.config.OpenAIConfig;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import com.tomirapaccioni.botplatform.runtime.domain.conversation.Message;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.IntentDetectionDTO;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.OpenAIChatRequest;
import com.tomirapaccioni.botplatform.runtime.infrastructure.ai.dto.OpenAIChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAIClient {

    private final OpenAIConfig openAIConfig;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public String generateResponse(ConversationContext context, String systemPrompt, Double temperature, Integer maxTokens) {
        if (!openAIConfig.isValid()) throw new IllegalStateException("Configuración de OpenAI inválida");
        try {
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
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(openAIConfig.getApiKey());
            ResponseEntity<OpenAIChatResponse> response = restTemplate.exchange(
                    openAIConfig.getBaseUrl() + "/chat/completions",
                    HttpMethod.POST,
                    new HttpEntity<>(request, headers),
                    OpenAIChatResponse.class);
            OpenAIChatResponse chatResponse = response.getBody();
            if (chatResponse == null || chatResponse.getChoices() == null || chatResponse.getChoices().isEmpty())
                throw new RuntimeException("Respuesta vacía de OpenAI");
            return chatResponse.getChoices().get(0).getMessage().getContent();
        } catch (Exception e) {
            log.error("Error al generar respuesta con IA: {}", e.getMessage(), e);
            throw new RuntimeException("Error al generar respuesta con IA: " + e.getMessage(), e);
        }
    }

    public IntentDetectionDTO detectIntent(String message, ConversationContext context) {
        if (!openAIConfig.isValid()) throw new IllegalStateException("Configuración de OpenAI inválida");
        try {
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
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(openAIConfig.getApiKey());
            ResponseEntity<OpenAIChatResponse> response = restTemplate.exchange(
                    openAIConfig.getBaseUrl() + "/chat/completions",
                    HttpMethod.POST,
                    new HttpEntity<>(request, headers),
                    OpenAIChatResponse.class);
            OpenAIChatResponse chatResponse = response.getBody();
            if (chatResponse == null || chatResponse.getChoices() == null || chatResponse.getChoices().isEmpty())
                throw new RuntimeException("Respuesta vacía de OpenAI");
            return parseIntentDetectionResponse(chatResponse.getChoices().get(0).getMessage().getContent());
        } catch (Exception e) {
            log.error("Error al detectar intención: {}", e.getMessage(), e);
            return IntentDetectionDTO.builder()
                    .intentName("GENERAL_QUERY")
                    .confidence(0.5)
                    .description("No se pudo detectar intención")
                    .detectionMethod("AI")
                    .entitiesJson("{}")
                    .build();
        }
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
            String role = switch (message.getRole()) { case USER -> "user"; case ASSISTANT -> "assistant"; case SYSTEM -> "system"; };
            m.put("role", role);
            m.put("content", message.getContent() != null ? message.getContent() : "");
            openAIMessages.add(m);
        }
        return openAIMessages;
    }
}
