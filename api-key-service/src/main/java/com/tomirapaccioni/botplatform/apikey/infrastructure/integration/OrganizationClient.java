package com.tomirapaccioni.botplatform.apikey.infrastructure.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrganizationClient {

    private final RestTemplate restTemplate;

    @Value("${app.identity.url:}")
    private String identityUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return identityUrl != null && !identityUrl.isBlank();
    }

    public boolean hasRoleAtLeast(Long organizationId, Long userId, String minRole) {
        if (!isConfigured() || organizationId == null || userId == null) return false;
        try {
            String url = UriComponentsBuilder.fromHttpUrl(identityUrl.replaceAll("/$", ""))
                    .path("/api/internal/organizations/check-member")
                    .queryParam("organizationId", organizationId)
                    .queryParam("userId", userId)
                    .queryParam("minRole", minRole != null ? minRole : "VIEWER")
                    .toUriString();
            HttpHeaders headers = new HttpHeaders();
            if (internalKey != null && !internalKey.isBlank()) headers.set("X-Internal-Key", internalKey);
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.debug("Organization check failed: orgId={} userId={} error={}", organizationId, userId, e.getMessage());
            return false;
        }
    }
}
