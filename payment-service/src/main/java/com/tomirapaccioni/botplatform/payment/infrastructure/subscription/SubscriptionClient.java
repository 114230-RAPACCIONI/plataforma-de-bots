package com.tomirapaccioni.botplatform.payment.infrastructure.subscription;

import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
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

    private final RestTemplate restTemplate;

    @Value("${app.subscription.url:}")
    private String subscriptionUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean onPaymentApproved(Long userId, SubscriptionPlan plan, String externalPaymentId) {
        if (subscriptionUrl == null || subscriptionUrl.isBlank()) {
            log.warn("app.subscription.url no configurado");
            return false;
        }
        String url = subscriptionUrl.trim().replaceAll("/$", "") + "/api/internal/on-payment-approved";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            headers.set("X-Internal-Key", internalKey);
        }
        Map<String, Object> body = Map.of(
                "userId", userId,
                "plan", plan.name(),
                "externalPaymentId", externalPaymentId != null ? externalPaymentId : ""
        );
        try {
            restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
            log.info("Notificado pago aprobado: userId={}, plan={}", userId, plan);
            return true;
        } catch (Exception e) {
            log.error("Error notificando pago aprobado a {}: {}", url, e.getMessage(), e);
            return false;
        }
    }

    public boolean onPaymentFailed(Long userId, String externalPaymentId) {
        if (subscriptionUrl == null || subscriptionUrl.isBlank()) {
            log.warn("app.subscription.url no configurado");
            return false;
        }
        String url = subscriptionUrl.trim().replaceAll("/$", "") + "/api/internal/on-payment-failed";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            headers.set("X-Internal-Key", internalKey);
        }
        Map<String, Object> body = Map.of(
                "userId", userId,
                "externalPaymentId", externalPaymentId != null ? externalPaymentId : ""
        );
        try {
            restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);
            log.info("Notificado pago fallido: userId={}", userId);
            return true;
        } catch (Exception e) {
            log.error("Error notificando pago fallido a {}: {}", url, e.getMessage(), e);
            return false;
        }
    }
}
