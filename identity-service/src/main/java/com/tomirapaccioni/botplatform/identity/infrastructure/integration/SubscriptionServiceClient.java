package com.tomirapaccioni.botplatform.identity.infrastructure.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Cliente HTTP para subscription-service (suscripción inicial tras registro).
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class SubscriptionServiceClient {

    private final RestTemplate restTemplate;

    @Value("${app.subscription.url:}")
    private String subscriptionUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return subscriptionUrl != null && !subscriptionUrl.isBlank();
    }

    private String base() {
        return subscriptionUrl.trim().replaceAll("/$", "");
    }

    private HttpHeaders internalHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            h.set("X-Internal-Key", internalKey);
        }
        return h;
    }

    /**
     * Crea la suscripción inicial (plan FREE) para el usuario recién registrado.
     */
    public boolean createInitialSubscription(Long userId) {
        if (!isConfigured()) {
            log.warn("subscription-service URL no configurada; no se crea suscripción inicial");
            return false;
        }
        try {
            HttpEntity<Map<String, Long>> entity = new HttpEntity<>(Map.of("userId", userId), internalHeaders());
            ResponseEntity<Map> resp = restTemplate.exchange(
                    base() + "/api/internal/create-initial",
                    HttpMethod.POST,
                    entity,
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful()) {
                log.info("Suscripción inicial creada para userId={}", userId);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.warn("Error creando suscripción inicial en subscription-service: {}", e.getMessage());
            return false;
        }
    }
}
