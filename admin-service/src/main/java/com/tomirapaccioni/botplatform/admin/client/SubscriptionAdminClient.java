package com.tomirapaccioni.botplatform.admin.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

@Component
public class SubscriptionAdminClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalKey;

    public SubscriptionAdminClient(RestTemplate restTemplate,
                                   @Value("${subscription.service.url:http://localhost:8084}") String baseUrl,
                                   @Value("${app.internal.key:}") String internalKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.replaceAll("/$", "");
        this.internalKey = internalKey != null ? internalKey : "";
    }

    public ResponseEntity<Map<String, Object>> listSubscriptions(int page, int size, Long userId, String status, String plan) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/api/internal/admin/subscriptions")
                .queryParam("page", page)
                .queryParam("size", size)
                .queryParamIfPresent("userId", java.util.Optional.ofNullable(userId))
                .queryParamIfPresent("status", java.util.Optional.ofNullable(status))
                .queryParamIfPresent("plan", java.util.Optional.ofNullable(plan))
                .toUriString();
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> getSubscriptionDetail(Long subscriptionId) {
        String url = baseUrl + "/api/internal/admin/subscriptions/" + subscriptionId;
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> changePlanByAdmin(Long subscriptionId, String plan, Long adminUserId) {
        String url = baseUrl + "/api/internal/admin/subscriptions/" + subscriptionId + "/plan";
        Map<String, String> body = Map.of("plan", plan);
        return restTemplate.exchange(url, HttpMethod.PATCH, new HttpEntity<>(body, headers(adminUserId)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> triggerActivationByAdmin(Long userId, String plan, String externalPaymentId, Long adminUserId) {
        String url = baseUrl + "/api/internal/admin/subscriptions/trigger-activation";
        Map<String, Object> body = new java.util.HashMap<>(Map.of("userId", userId, "plan", plan));
        if (externalPaymentId != null && !externalPaymentId.isBlank()) {
            body.put("externalPaymentId", externalPaymentId);
        }
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers(adminUserId)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    private HttpHeaders headers(Long adminUserId) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        if (!internalKey.isBlank()) h.set("X-Internal-Key", internalKey);
        if (adminUserId != null) h.set("X-Admin-User-Id", String.valueOf(adminUserId));
        return h;
    }
}
