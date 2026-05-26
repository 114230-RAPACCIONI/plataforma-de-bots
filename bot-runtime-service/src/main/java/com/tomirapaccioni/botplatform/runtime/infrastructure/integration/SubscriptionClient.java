package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import com.github.benmanes.caffeine.cache.Cache;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.Subscription;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class SubscriptionClient {

    private static final String CIRCUIT_BREAKER_NAME = "subscription";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired(required = false)
    private Cache<Long, Optional<Subscription>> subscriptionCache;

    @Autowired(required = false)
    private Cache<Long, Boolean> canProcessMessageCache;

    @Value("${app.subscription.url:}")
    private String subscriptionUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return subscriptionUrl != null && !subscriptionUrl.isBlank();
    }

    private String base() {
        return subscriptionUrl.trim().replaceAll("/$", "");
    }

    private HttpHeaders withUserId(Long userId) {
        HttpHeaders h = new HttpHeaders();
        if (internalKey != null && !internalKey.isBlank()) h.set("X-Internal-Key", internalKey);
        if (userId != null) h.set("X-User-Id", String.valueOf(userId));
        return h;
    }

    public Optional<Subscription> getActiveSubscription(Long userId) {
        if (!isConfigured() || userId == null) return Optional.empty();
        if (subscriptionCache != null) {
            Optional<Subscription> cached = subscriptionCache.getIfPresent(userId);
            if (cached != null) return cached;
        }
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            Optional<Subscription> result = cb.executeSupplier(() -> {
                String url = UriComponentsBuilder.fromHttpUrl(base() + "/api/subscriptions/active").queryParam("userId", userId).toUriString();
                ResponseEntity<Subscription> r = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(withUserId(userId)), Subscription.class);
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null) ? Optional.of(r.getBody()) : Optional.<Subscription>empty();
            });
            if (subscriptionCache != null) subscriptionCache.put(userId, result);
            return result;
        } catch (Exception e) {
            log.debug("Error getActiveSubscription (or circuit open): {}", e.getMessage());
            return Optional.empty();
        }
    }

    public boolean canCreateBot(Long userId, int currentCount) {
        if (!isConfigured()) return false;
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return Boolean.TRUE.equals(cb.executeSupplier(() -> {
                String url = UriComponentsBuilder.fromHttpUrl(base() + "/api/subscriptions/can-create-bot")
                        .queryParam("userId", userId).queryParam("currentCount", currentCount).toUriString();
                ResponseEntity<Map> r = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(withUserId(userId)), Map.class);
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null) ? r.getBody().get("allowed") : Boolean.FALSE;
            }));
        } catch (Exception e) {
            log.debug("Error canCreateBot (or circuit open): {}", e.getMessage());
            return false;
        }
    }

    public boolean canProcessMessage(Long userId) {
        if (!isConfigured()) return false;
        if (userId == null) return false;
        if (canProcessMessageCache != null) {
            Boolean cached = canProcessMessageCache.getIfPresent(userId);
            if (cached != null) return cached;
        }
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            boolean result = Boolean.TRUE.equals(cb.executeSupplier(() -> {
                String url = UriComponentsBuilder.fromHttpUrl(base() + "/api/subscriptions/can-process-message").queryParam("userId", userId).toUriString();
                ResponseEntity<Map> r = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(withUserId(userId)), Map.class);
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null) ? r.getBody().get("allowed") : Boolean.FALSE;
            }));
            if (canProcessMessageCache != null) canProcessMessageCache.put(userId, result);
            return result;
        } catch (Exception e) {
            log.debug("Error canProcessMessage (or circuit open): {}", e.getMessage());
            return false;
        }
    }

    public int getCurrentMessageCount(Long userId) {
        if (!isConfigured()) return 0;
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return cb.executeSupplier(() -> {
                String url = UriComponentsBuilder.fromHttpUrl(base() + "/api/subscriptions/usage").queryParam("userId", userId).toUriString();
                ResponseEntity<Map> r = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(withUserId(userId)), Map.class);
                if (r.getStatusCode().is2xxSuccessful() && r.getBody() != null && r.getBody().containsKey("currentCount"))
                    return ((Number) r.getBody().get("currentCount")).intValue();
                return 0;
            });
        } catch (Exception e) {
            log.debug("Error getCurrentMessageCount (or circuit open): {}", e.getMessage());
            return 0;
        }
    }

    public void recordMessage(Long userId) {
        recordMessage(userId, null);
    }

    public void recordMessage(Long userId, String idempotencyKey) {
        if (!isConfigured()) return;
        int maxAttempts = (idempotencyKey != null && !idempotencyKey.isBlank()) ? 3 : 1;
        int attempt = 0;
        while (attempt < maxAttempts) {
            try {
                attempt++;
                HttpHeaders headers = withUserId(userId);
                if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                    headers.set("X-Idempotency-Key", idempotencyKey);
                }
                CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
                cb.executeRunnable(() ->
                    restTemplate.exchange(base() + "/api/subscriptions/record-message?userId=" + userId,
                            HttpMethod.POST, new HttpEntity<>(headers), Map.class));
                return;
            } catch (Exception e) {
                log.warn("Error recordMessage attempt {}/{} (or circuit open): {}", attempt, maxAttempts, e.getMessage());
                if (attempt < maxAttempts && idempotencyKey != null && !idempotencyKey.isBlank()) {
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                } else {
                    return;
                }
            }
        }
    }
}
