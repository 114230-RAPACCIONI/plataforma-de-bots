package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class IdentityClient {

    private static final String CIRCUIT_BREAKER_NAME = "identity";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Value("${app.identity.url:}")
    private String identityUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public UserInfo getUserById(Long userId) {
        if (identityUrl == null || identityUrl.isBlank()) {
            log.warn("app.identity.url no configurado");
            return null;
        }
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return cb.executeSupplier(() -> {
                String url = identityUrl.trim().replaceAll("/$", "") + "/api/internal/users/" + userId;
                HttpHeaders headers = new HttpHeaders();
                if (internalKey != null && !internalKey.isBlank()) {
                    headers.set("X-Internal-Key", internalKey);
                }
                @SuppressWarnings("unchecked")
                ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);
                if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                    Map<String, Object> body = resp.getBody();
                    UserInfo info = new UserInfo();
                    info.id = body.get("id") != null ? ((Number) body.get("id")).longValue() : null;
                    info.email = (String) body.get("email");
                    info.name = (String) body.get("name");
                    return info;
                }
                return null;
            });
        } catch (Exception e) {
            log.warn("Error obteniendo usuario {} de identity (or circuit open): {}", userId, e.getMessage());
            return null;
        }
    }

    public static class UserInfo {
        public Long id;
        public String email;
        public String name;
    }
}
