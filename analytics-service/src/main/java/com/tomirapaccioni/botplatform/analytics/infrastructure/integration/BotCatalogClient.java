package com.tomirapaccioni.botplatform.analytics.infrastructure.integration;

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
import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class BotCatalogClient {

    private final RestTemplate restTemplate;

    @Value("${app.bot-catalog.url:}")
    private String botCatalogUrl;

    private String base() {
        return botCatalogUrl != null && !botCatalogUrl.isBlank()
                ? botCatalogUrl.trim().replaceAll("/$", "") : "";
    }

    public boolean isConfigured() {
        return botCatalogUrl != null && !botCatalogUrl.isBlank();
    }

    /**
     * Lista de bots del usuario (cada uno con id, name, type, active).
     */
    public List<Map<String, Object>> getBots(String authorizationHeader) {
        if (!isConfigured()) return List.of();
        try {
            HttpHeaders headers = new HttpHeaders();
            if (authorizationHeader != null && !authorizationHeader.isBlank()) {
                headers.set("Authorization", authorizationHeader);
            }
            ResponseEntity<List<Map<String, Object>>> resp = restTemplate.exchange(
                    base() + "/api/user/bots",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {});
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("Error obteniendo bots de bot-catalog-service: {}", e.getMessage());
        }
        return List.of();
    }

    /**
     * Un bot por ID (para el usuario autenticado).
     */
    public Map<String, Object> getBotById(String botId, String authorizationHeader) {
        if (!isConfigured() || botId == null || botId.isBlank()) return null;
        try {
            HttpHeaders headers = new HttpHeaders();
            if (authorizationHeader != null && !authorizationHeader.isBlank()) {
                headers.set("Authorization", authorizationHeader);
            }
            ResponseEntity<Map> resp = restTemplate.exchange(
                    base() + "/api/user/bots/" + botId,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("Error obteniendo bot {}: {}", botId, e.getMessage());
        }
        return null;
    }

    public long countActiveBots(List<Map<String, Object>> bots) {
        if (bots == null) return 0;
        return bots.stream()
                .filter(b -> Boolean.TRUE.equals(b.get("active")))
                .count();
    }
}
