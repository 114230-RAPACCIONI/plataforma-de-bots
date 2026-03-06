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
public class BotCatalogAdminClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalKey;

    public BotCatalogAdminClient(RestTemplate restTemplate,
                                 @Value("${bot.catalog.service.url:http://localhost:8086}") String baseUrl,
                                 @Value("${app.internal.key:}") String internalKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.replaceAll("/$", "");
        this.internalKey = internalKey != null ? internalKey : "";
    }

    public ResponseEntity<Map<String, Object>> listBots(int page, int size, Long userId, Long organizationId, Boolean active) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/api/internal/admin/bots")
                .queryParam("page", page)
                .queryParam("size", size)
                .queryParamIfPresent("userId", java.util.Optional.ofNullable(userId))
                .queryParamIfPresent("organizationId", java.util.Optional.ofNullable(organizationId))
                .queryParamIfPresent("active", java.util.Optional.ofNullable(active))
                .toUriString();
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> getBotDetail(String botId) {
        String url = baseUrl + "/api/internal/admin/bots/" + botId;
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> setBotActiveByAdmin(String botId, boolean active, Long adminUserId) {
        String url = baseUrl + "/api/internal/admin/bots/" + botId + "/active";
        Map<String, Boolean> body = Map.of("active", active);
        return restTemplate.exchange(url, HttpMethod.PATCH, new HttpEntity<>(body, headers(adminUserId)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    private HttpHeaders headers(Long adminUserId) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        if (!internalKey.isBlank()) h.set("X-Internal-Key", internalKey);
        if (adminUserId != null) h.set("X-Admin-User-Id", String.valueOf(adminUserId));
        return h;
    }
}
