package com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class SubscriptionClient {

    private final RestTemplate restTemplate;

    @Value("${app.subscription.url:}")
    private String subscriptionUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    /**
     * Si es true y subscription-service falla (red, timeout, 5xx al propagar excepción), se permite crear bot.
     * Por defecto false (fail-closed): sin verificación fiable no se crea bot (evita bypass del límite por plan).
     */
    @Value("${app.subscription.bot-limit.fail-open:false}")
    private boolean botLimitFailOpen;

    public boolean isConfigured() {
        return subscriptionUrl != null && !subscriptionUrl.isBlank();
    }

    private String base() {
        return subscriptionUrl.trim().replaceAll("/$", "");
    }

    private org.springframework.http.HttpHeaders headersWithUserId(Long userId) {
        org.springframework.http.HttpHeaders h = new org.springframework.http.HttpHeaders();
        if (internalKey != null && !internalKey.isBlank()) h.set("X-Internal-Key", internalKey);
        if (userId != null) h.set("X-User-Id", String.valueOf(userId));
        return h;
    }

    /**
     * Consulta al subscription-service si el usuario puede crear un bot más (según límite del plan).
     * Ante error de red/timeout: por defecto no permite crear (fail-closed). Activar
     * {@code app.subscription.bot-limit.fail-open=true} solo en entornos donde aceptes ese riesgo.
     */
    public boolean canCreateBot(Long userId, int currentBotCount) {
        if (!isConfigured()) return true; // Sin subscription configurado: permitir (compatibilidad)
        try {
            String url = UriComponentsBuilder.fromHttpUrl(base() + "/api/subscriptions/can-create-bot")
                    .queryParam("userId", userId)
                    .queryParam("currentCount", currentBotCount)
                    .toUriString();
            ResponseEntity<Map> r = restTemplate.exchange(url, HttpMethod.GET,
                    new HttpEntity<>(headersWithUserId(userId)), Map.class);
            if (r.getStatusCode().is2xxSuccessful() && r.getBody() != null)
                return Boolean.TRUE.equals(r.getBody().get("allowed"));
            return false; // Respuesta 4xx/5xx: no permitir
        } catch (Exception e) {
            if (botLimitFailOpen) {
                log.warn("Error canCreateBot userId={} count={}: {}. fail-open=true → se permite crear.", userId, currentBotCount, e.getMessage());
                return true;
            }
            log.warn("Error canCreateBot userId={} count={}: {}. fail-open=false → NO se permite crear (límite por plan).", userId, currentBotCount, e.getMessage());
            return false;
        }
    }
}
