package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Cliente para disparar eventos al webhook-service (dispatch). No bloquea el flujo; errores se registran y se ignoran.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class WebhookClient {

    private static final String CIRCUIT_BREAKER_NAME = "webhook";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Value("${app.webhook.url:}")
    private String webhookUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return webhookUrl != null && !webhookUrl.isBlank();
    }

    public void dispatch(Long userId, String eventType, Map<String, Object> payload) {
        if (!isConfigured() || userId == null || eventType == null) return;
        String url = webhookUrl.trim().replaceAll("/$", "") + "/api/internal/webhooks/dispatch";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            headers.set("X-Internal-Key", internalKey);
        }
        Map<String, Object> body = Map.of(
                "userId", userId,
                "eventType", eventType,
                "payload", payload != null ? payload : Map.of()
        );
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            cb.executeRunnable(() -> restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class));
            log.debug("Webhook dispatch ok: eventType={}, userId={}", eventType, userId);
        } catch (Exception e) {
            log.warn("Webhook dispatch error (or circuit open): eventType={}, userId={}, error={}", eventType, userId, e.getMessage());
        }
    }
}
