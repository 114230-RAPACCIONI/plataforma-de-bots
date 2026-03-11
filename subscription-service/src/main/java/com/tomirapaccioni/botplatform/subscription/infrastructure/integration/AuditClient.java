package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuditClient {

    private static final String CIRCUIT_BREAKER_NAME = "audit";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Value("${app.audit.url:}")
    private String auditServiceUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    @Async
    public void record(Long userId, String action, String resourceType, String resourceId, String metadata) {
        if (auditServiceUrl == null || auditServiceUrl.isBlank()) return;
        String url = auditServiceUrl.replaceAll("/$", "") + "/api/internal/audit/events";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) headers.set("X-Internal-Key", internalKey);
        Map<String, Object> body = new HashMap<>(Map.of("userId", userId, "action", action));
        if (resourceType != null) body.put("resourceType", resourceType);
        if (resourceId != null) body.put("resourceId", resourceId);
        if (metadata != null) body.put("metadata", metadata);
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            cb.executeRunnable(() -> restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class));
        } catch (Exception e) {
            log.debug("Audit record failed (or circuit open): action={} error={}", action, e.getMessage());
        }
    }
}
