package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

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

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationClient {

    private static final String CIRCUIT_BREAKER_NAME = "notification";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Value("${app.notification.url:}")
    private String notificationUrl;

    @Value("${app.frontend.base-url:http://localhost:4200}")
    private String frontendBaseUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean sendSubscriptionActivated(String to, String name, String plan) {
        return post("subscription-activated", Map.of(
                "to", to,
                "name", name != null ? name : "",
                "plan", plan != null ? plan : "",
                "dashboardUrl", frontendBaseUrl + "/dashboard"
        ));
    }

    public boolean sendPaymentFailed(String to, String name, String plan) {
        return post("payment-failed", Map.of(
                "to", to,
                "name", name != null ? name : "",
                "plan", plan != null ? plan : "",
                "paymentUrl", frontendBaseUrl + "/subscription"
        ));
    }

    public boolean sendMessageLimit(String to, String name, int currentCount, int limit, double usagePercentage) {
        return post("message-limit", Map.of(
                "to", to,
                "name", name != null ? name : "",
                "currentCount", currentCount,
                "limit", limit,
                "usagePercentage", usagePercentage,
                "dashboardUrl", frontendBaseUrl + "/dashboard"
        ));
    }

    /**
     * Notifica al usuario que su suscripcion expiro (downgrade a FREE).
     * Usado por SubscriptionExpirationScheduler. Lo invocamos con userId; el
     * notification-service hace lookup del email del usuario.
     */
    public boolean notifySubscriptionExpired(Long userId, String previousPlan) {
        if (userId == null) return false;
        return post("subscription-expired", Map.of(
                "userId", userId,
                "previousPlan", previousPlan != null ? previousPlan : "",
                "subscriptionUrl", frontendBaseUrl + "/subscription"
        ));
    }

    private boolean post(String path, Map<String, Object> body) {
        if (notificationUrl == null || notificationUrl.isBlank()) return false;
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return Boolean.TRUE.equals(cb.executeSupplier(() -> {
                String url = notificationUrl.trim().replaceAll("/$", "") + "/api/notifications/" + path;
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                if (internalKey != null && !internalKey.isBlank()) {
                    headers.set("X-Internal-Key", internalKey);
                }
                restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
                return true;
            }));
        } catch (Exception e) {
            log.warn("Error enviando notificación {} (or circuit open): {}", path, e.getMessage());
            return false;
        }
    }
}
