package com.tomirapaccioni.botplatform.knowledge.infrastructure.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class BotCatalogClient {

    private final RestTemplate restTemplate;

    @Value("${app.bot-catalog.url:}")
    private String botCatalogUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    /**
     * Verifica si el usuario es dueño del bot (bot.userId == userId). Retorna true solo si el bot existe y pertenece al usuario.
     */
    public boolean isBotOwnedByUser(String botId, Long userId) {
        if (botId == null || userId == null || botCatalogUrl == null || botCatalogUrl.isBlank()) return false;
        try {
            String url = botCatalogUrl.replaceAll("/$", "") + "/api/internal/bots/" + botId;
            HttpHeaders headers = new HttpHeaders();
            if (internalKey != null && !internalKey.isBlank()) headers.set("X-Internal-Key", internalKey);
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(headers), new ParameterizedTypeReference<>() {});
            if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) return false;
            Object uid = resp.getBody().get("userId");
            if (uid instanceof Number) return ((Number) uid).longValue() == userId;
            if (uid != null) return uid.toString().equals(userId.toString());
            return false;
        } catch (Exception e) {
            log.debug("Error checking bot ownership: {}", e.getMessage());
            return false;
        }
    }
}
