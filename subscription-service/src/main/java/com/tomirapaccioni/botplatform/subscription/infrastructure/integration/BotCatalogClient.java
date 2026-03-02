package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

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

/**
 * Cliente para bot-catalog-service (llamadas internas con X-Internal-Key).
 * Usado para obtener cantidad de bots del usuario en el endpoint de uso.
 */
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
     * Devuelve la cantidad de bots del usuario. 0 si el servicio no está configurado o falla.
     */
    public int getBotCountByUserId(Long userId) {
        List<Map<String, Object>> bots = getBotsByUserId(userId);
        return bots != null ? bots.size() : 0;
    }

    /**
     * Lista bots del usuario (para desglose de uso). Retorna lista vacía si falla.
     */
    public List<Map<String, Object>> getBotsByUserId(Long userId) {
        if (userId == null || botCatalogUrl == null || botCatalogUrl.isBlank()) {
            return List.of();
        }
        try {
            String url = botCatalogUrl.trim().replaceAll("/$", "") + "/api/internal/bots/by-user/" + userId;
            HttpHeaders headers = new HttpHeaders();
            if (internalKey != null && !internalKey.isBlank()) {
                headers.set("X-Internal-Key", internalKey);
            }
            ResponseEntity<List<Map<String, Object>>> resp = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {}
            );
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.debug("Error obteniendo bots del usuario {} desde bot-catalog: {}", userId, e.getMessage());
        }
        return List.of();
    }
}
