package com.tomirapaccioni.botplatform.gateway.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Obtiene rate_limit_rpm desde subscription-service con caché TTL 60s.
 */
@Slf4j
@Component
public class SubscriptionRateLimitClientImpl implements SubscriptionRateLimitClient {

    private static final String RATE_LIMITS_PATH = "/api/internal/subscription/rate-limits";
    private static final long CACHE_TTL_SECONDS = 60;

    private final WebClient webClient;
    private final String subscriptionServiceUrl;
    private final String internalKey;
    private final ConcurrentHashMap<Long, CachedRpm> cache = new ConcurrentHashMap<>();

    public SubscriptionRateLimitClientImpl(WebClient webClient,
                                            @Value("${app.subscription-service-url:${SUBSCRIPTION_SERVICE_URL:http://localhost:8084}}") String subscriptionServiceUrl,
                                            @Value("${app.internal-key:}") String internalKey) {
        this.webClient = webClient;
        this.subscriptionServiceUrl = subscriptionServiceUrl != null ? subscriptionServiceUrl.trim().replaceAll("/$", "") : "";
        this.internalKey = internalKey != null ? internalKey : "";
    }

    @Override
    public Mono<Integer> getRateLimitRpm(Long userId) {
        if (userId == null || !StringUtils.hasText(subscriptionServiceUrl)) {
            return Mono.empty();
        }
        CachedRpm cached = cache.get(userId);
        if (cached != null && !cached.isExpired()) {
            return Mono.just(cached.rpm);
        }
        String url = subscriptionServiceUrl + RATE_LIMITS_PATH + "?userId=" + userId;
        return webClient.get()
                .uri(url)
                .headers(h -> {
                    if (StringUtils.hasText(internalKey)) {
                        h.set("X-Internal-Key", internalKey);
                    }
                })
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(2))
                .map(body -> {
                    Object rpmObj = body != null ? body.get("rate_limit_rpm") : null;
                    int rpm = rpmObj instanceof Number ? ((Number) rpmObj).intValue() : -1;
                    cache.put(userId, new CachedRpm(rpm));
                    return rpm;
                })
                .doOnError(e -> log.debug("Rate limits fetch failed for userId={}: {}", userId, e.getMessage()))
                .onErrorReturn(-1);
    }

    private static class CachedRpm {
        final int rpm;
        final long expiresAt = System.currentTimeMillis() + CACHE_TTL_SECONDS * 1000;

        CachedRpm(int rpm) {
            this.rpm = rpm;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
