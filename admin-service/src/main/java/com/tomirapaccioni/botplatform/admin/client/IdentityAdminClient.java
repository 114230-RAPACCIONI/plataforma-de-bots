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

/**
 * Cliente HTTP para endpoints internos de admin del identity-service.
 */
@Component
public class IdentityAdminClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalKey;

    public IdentityAdminClient(RestTemplate restTemplate,
                               @Value("${identity.service.url:http://localhost:8081}") String baseUrl,
                               @Value("${app.internal.key:}") String internalKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.replaceAll("/$", "");
        this.internalKey = internalKey != null ? internalKey : "";
    }

    public ResponseEntity<Map<String, Object>> listUsers(int page, int size, String email, String status) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/api/internal/admin/users")
                .queryParam("page", page)
                .queryParam("size", size)
                .queryParamIfPresent("email", java.util.Optional.ofNullable(email))
                .queryParamIfPresent("status", java.util.Optional.ofNullable(status))
                .toUriString();
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> getUserDetail(Long userId) {
        String url = baseUrl + "/api/internal/admin/users/" + userId;
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> listOrganizations(int page, int size) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/api/internal/admin/organizations")
                .queryParam("page", page)
                .queryParam("size", size)
                .toUriString();
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> getOrganizationDetail(Long organizationId) {
        String url = baseUrl + "/api/internal/admin/organizations/" + organizationId;
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(null)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> setUserStatus(Long userId, String status, Long adminUserId) {
        String url = baseUrl + "/api/internal/admin/users/" + userId + "/status";
        Map<String, String> body = Map.of("status", status);
        return restTemplate.exchange(url, HttpMethod.PATCH, new HttpEntity<>(body, headers(adminUserId)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> verifyEmailByAdmin(Long userId, Long adminUserId) {
        String url = baseUrl + "/api/internal/admin/users/" + userId + "/verify-email";
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(headers(adminUserId)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    public ResponseEntity<Map<String, Object>> setPasswordByAdmin(Long userId, String newPassword, Long adminUserId) {
        String url = baseUrl + "/api/internal/admin/users/" + userId + "/reset-password";
        Map<String, String> body = Map.of("newPassword", newPassword);
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers(adminUserId)), new ParameterizedTypeReference<Map<String, Object>>() {});
    }

    private HttpHeaders headers(Long adminUserId) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
        if (!internalKey.isBlank()) {
            h.set("X-Internal-Key", internalKey);
        }
        if (adminUserId != null) {
            h.set("X-Admin-User-Id", String.valueOf(adminUserId));
        }
        return h;
    }
}
