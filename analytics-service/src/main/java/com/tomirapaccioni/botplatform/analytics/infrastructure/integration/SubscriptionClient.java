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

import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class SubscriptionClient {

    private final RestTemplate restTemplate;

    @Value("${app.subscription.url:}")
    private String subscriptionUrl;

    private String base() {
        return subscriptionUrl != null && !subscriptionUrl.isBlank()
                ? subscriptionUrl.trim().replaceAll("/$", "") : "";
    }

    public boolean isConfigured() {
        return subscriptionUrl != null && !subscriptionUrl.isBlank();
    }

    /**
     * Obtiene uso actual del usuario (currentCount, messageLimit, usagePercentage).
     * Requiere Authorization: Bearer para que subscription resuelva el userId.
     */
    public Map<String, Object> getUsage(String authorizationHeader) {
        if (!isConfigured()) return Map.of();
        try {
            HttpHeaders headers = new HttpHeaders();
            if (authorizationHeader != null && !authorizationHeader.isBlank()) {
                headers.set("Authorization", authorizationHeader);
            }
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    base() + "/api/subscriptions/usage",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() {});
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                return resp.getBody();
            }
        } catch (Exception e) {
            log.warn("Error obteniendo usage de subscription-service: {}", e.getMessage());
        }
        return Map.of();
    }
}
