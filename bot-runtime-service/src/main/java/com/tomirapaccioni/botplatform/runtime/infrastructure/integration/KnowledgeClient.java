package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;

/**
 * Cliente para búsqueda RAG en knowledge-service (top-k chunks por query).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeClient {

    private static final String CIRCUIT_BREAKER_NAME = "knowledge";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Value("${app.knowledge.url:}")
    private String knowledgeServiceUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return knowledgeServiceUrl != null && !knowledgeServiceUrl.isBlank();
    }

    /**
     * Busca chunks relevantes para el bot y la query. Retorna lista vacía si no configurado o falla.
     */
    @SuppressWarnings("unchecked")
    public List<String> search(String botId, String query, int topK) {
        if (!isConfigured() || botId == null || query == null || query.isBlank()) return List.of();
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return cb.executeSupplier(() -> {
                String url = UriComponentsBuilder.fromHttpUrl(knowledgeServiceUrl.replaceAll("/$", ""))
                        .path("/api/internal/knowledge/bots/{botId}/search")
                        .queryParam("query", query)
                        .queryParam("topK", Math.min(Math.max(1, topK), 20))
                        .buildAndExpand(botId)
                        .toUriString();
                HttpHeaders headers = new HttpHeaders();
                if (internalKey != null && !internalKey.isBlank()) headers.set("X-Internal-Key", internalKey);
                ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                        url, HttpMethod.GET, new HttpEntity<>(headers), new ParameterizedTypeReference<>() {});
                if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) return List.<String>of();
                Object chunks = resp.getBody().get("chunks");
                if (chunks instanceof List<?> list) {
                    return list.stream()
                            .filter(s -> s instanceof String)
                            .map(String.class::cast)
                            .toList();
                }
                return List.of();
            });
        } catch (Exception e) {
            log.debug("Knowledge search failed (or circuit open): botId={} error={}", botId, e.getMessage());
            return List.of();
        }
    }
}
