package com.tomirapaccioni.botplatform.payment.infrastructure.subscription;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Cliente para notificar al monolito (o subscription-service) pago aprobado/fallido.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionClient {

    private static final String CIRCUIT_BREAKER_NAME = "subscription";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Value("${app.subscription.url:}")
    private String subscriptionUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    @Value("${app.payment.subscription-retry-max:3}")
    private int retryMax = 3;

    @Value("${app.payment.subscription-retry-delay-ms:1000}")
    private long retryDelayMs = 1000;

    public boolean onPaymentApproved(Long userId, SubscriptionPlan plan, String externalPaymentId) {
        if (subscriptionUrl == null || subscriptionUrl.isBlank()) {
            log.warn("app.subscription.url no configurado");
            return false;
        }
        String url = subscriptionUrl.trim().replaceAll("/$", "") + "/api/internal/on-payment-approved";
        Map<String, Object> body = Map.of(
                "userId", userId,
                "plan", plan.name(),
                "externalPaymentId", externalPaymentId != null ? externalPaymentId : ""
        );
        boolean ok = postWithRetry(url, body, "pago aprobado", userId, plan.name());
        if (ok) log.info("Notificado pago aprobado: userId={}, plan={}", userId, plan);
        return ok;
    }

    public boolean onPaymentFailed(Long userId, String externalPaymentId) {
        if (subscriptionUrl == null || subscriptionUrl.isBlank()) {
            log.warn("app.subscription.url no configurado");
            return false;
        }
        String url = subscriptionUrl.trim().replaceAll("/$", "") + "/api/internal/on-payment-failed";
        Map<String, Object> body = Map.of(
                "userId", userId,
                "externalPaymentId", externalPaymentId != null ? externalPaymentId : ""
        );
        boolean ok = postWithRetry(url, body, "pago fallido", userId, null);
        if (ok) log.info("Notificado pago fallido: userId={}", userId);
        return ok;
    }

    private boolean postWithRetry(String url, Map<String, Object> body, String desc, Long userId, String plan) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            headers.set("X-Internal-Key", internalKey);
        }
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        for (int attempt = 1; attempt <= retryMax; attempt++) {
            try {
                cb.executeRunnable(() -> restTemplate.exchange(url, HttpMethod.POST, entity, Map.class));
                return true;
            } catch (Exception e) {
                log.warn("Intento {}/{} notificación {} a {}: {}", attempt, retryMax, desc, url, e.getMessage());
                if (attempt < retryMax) {
                    try {
                        Thread.sleep(retryDelayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        log.error("Retry interrumpido");
                        return false;
                    }
                } else {
                    log.error("Error notificando {} a {} tras {} intentos: {}", desc, url, retryMax, e.getMessage(), e);
                    return false;
                }
            }
        }
        return false;
    }
}
