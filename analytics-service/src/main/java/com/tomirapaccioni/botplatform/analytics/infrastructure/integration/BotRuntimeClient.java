package com.tomirapaccioni.botplatform.analytics.infrastructure.integration;

import com.tomirapaccioni.botplatform.analytics.application.dto.ConversationMessageDTO;
import com.tomirapaccioni.botplatform.analytics.application.dto.ConversationSummaryDTO;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class BotRuntimeClient {

    private final RestTemplate restTemplate;

    @Value("${app.bot-runtime.url:}")
    private String botRuntimeUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    private String base() {
        return botRuntimeUrl != null && !botRuntimeUrl.isBlank()
                ? botRuntimeUrl.trim().replaceAll("/$", "") : "";
    }

    public boolean isConfigured() {
        return botRuntimeUrl != null && !botRuntimeUrl.isBlank();
    }

    /**
     * Resúmenes de conversaciones del usuario (X-Internal-Key + X-User-Id).
     */
    public List<ConversationSummaryDTO> getConversations(Long userId) {
        if (!isConfigured() || userId == null) return List.of();
        try {
            HttpHeaders headers = new HttpHeaders();
            if (internalKey != null && !internalKey.isBlank()) {
                headers.set("X-Internal-Key", internalKey);
            }
            headers.set("X-User-Id", String.valueOf(userId));
            ResponseEntity<List<ConversationSummaryDTO>> resp = restTemplate.exchange(
                    base() + "/api/internal/conversations",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {});
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("Error obteniendo conversaciones de bot-runtime-service: {}", e.getMessage());
        }
        return List.of();
    }

    /**
     * Mensajes de una conversación (X-Internal-Key + X-User-Id).
     */
    public List<ConversationMessageDTO> getConversationMessages(String sessionId, Long userId) {
        if (!isConfigured() || sessionId == null || sessionId.isBlank() || userId == null) return List.of();
        try {
            HttpHeaders headers = new HttpHeaders();
            if (internalKey != null && !internalKey.isBlank()) {
                headers.set("X-Internal-Key", internalKey);
            }
            headers.set("X-User-Id", String.valueOf(userId));
            ResponseEntity<List<ConversationMessageDTO>> resp = restTemplate.exchange(
                    base() + "/api/internal/conversations/" + sessionId + "/messages",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {});
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("Error obteniendo mensajes de conversación: {}", e.getMessage());
        }
        return List.of();
    }
}
