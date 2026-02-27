package com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration;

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

/**
 * Cliente para enviar eventos de auditoría al audit-service (fire-and-forget, no bloquea).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditClient {

    private final RestTemplate restTemplate;

    @Value("${app.audit.url:}")
    private String auditServiceUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    @Async
    public void record(Long userId, String action, String resourceType, String resourceId, String metadata) {
        if (auditServiceUrl == null || auditServiceUrl.isBlank()) {
            log.trace("Audit disabled: app.audit.url not set");
            return;
        }
        String url = auditServiceUrl.replaceAll("/$", "") + "/api/internal/audit/events";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            headers.set("X-Internal-Key", internalKey);
        }
        Map<String, Object> body = new HashMap<>(Map.of("userId", userId, "action", action));
        if (resourceType != null) body.put("resourceType", resourceType);
        if (resourceId != null) body.put("resourceId", resourceId);
        if (metadata != null) body.put("metadata", metadata);
        try {
            var response = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), Map.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                log.debug("Audit service returned {} for action={}", response.getStatusCode(), action);
            }
        } catch (Exception e) {
            log.debug("Audit record failed (non-blocking): action={} error={}", action, e.getMessage());
        }
    }

}
