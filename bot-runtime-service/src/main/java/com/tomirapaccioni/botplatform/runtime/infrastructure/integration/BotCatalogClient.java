package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import com.github.benmanes.caffeine.cache.Cache;
import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.bot.BotConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@Slf4j
@RequiredArgsConstructor
public class BotCatalogClient {

    private static final String CIRCUIT_BREAKER_NAME = "botCatalog";

    private final RestTemplate restTemplate;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired(required = false)
    private Cache<String, Optional<Bot>> botCache;

    @Value("${app.bot-catalog.url:}")
    private String botCatalogUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return botCatalogUrl != null && !botCatalogUrl.isBlank();
    }

    private String base() {
        return botCatalogUrl.trim().replaceAll("/$", "");
    }

    private HttpHeaders internalHeaders() {
        HttpHeaders h = new HttpHeaders();
        if (internalKey != null && !internalKey.isBlank()) h.set("X-Internal-Key", internalKey);
        return h;
    }

    public Optional<Bot> getBotById(String botId) {
        if (!isConfigured() || botId == null) return Optional.empty();
        if (botCache != null) {
            Optional<Bot> cached = botCache.getIfPresent(botId);
            if (cached != null) return cached;
        }
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            Optional<Bot> result = cb.executeSupplier(() -> {
                ResponseEntity<Bot> r = restTemplate.exchange(
                        base() + "/api/internal/bots/" + botId,
                        HttpMethod.GET,
                        new HttpEntity<>(internalHeaders()),
                        Bot.class);
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null)
                        ? Optional.of(r.getBody()) : Optional.<Bot>empty();
            });
            if (botCache != null) botCache.put(botId, result);
            return result;
        } catch (Exception e) {
            log.debug("Error getBotById (or circuit open): {}", e.getMessage());
            return Optional.empty();
        }
    }

    public boolean isBotActive(String botId) {
        if (!isConfigured() || botId == null) return false;
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return Boolean.TRUE.equals(cb.executeSupplier(() -> {
                ResponseEntity<Map> r = restTemplate.exchange(
                        base() + "/api/internal/bots/" + botId + "/active",
                        HttpMethod.GET,
                        new HttpEntity<>(internalHeaders()),
                        Map.class);
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null)
                        ? r.getBody().get("active") : Boolean.FALSE;
            }));
        } catch (Exception e) {
            log.debug("Error isBotActive (or circuit open): {}", e.getMessage());
            return false;
        }
    }

    public Optional<BotConfig> getBotConfig(String botId) {
        if (!isConfigured() || botId == null) return Optional.empty();
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return cb.executeSupplier(() -> {
                ResponseEntity<BotConfig> r = restTemplate.exchange(
                        base() + "/api/internal/bots/" + botId + "/config",
                        HttpMethod.GET,
                        new HttpEntity<>(internalHeaders()),
                        BotConfig.class);
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null)
                        ? Optional.of(r.getBody()) : Optional.<BotConfig>empty();
            });
        } catch (Exception e) {
            log.debug("Error getBotConfig (or circuit open): {}", e.getMessage());
            return Optional.empty();
        }
    }

    public List<Bot> getBotsByUserId(Long userId) {
        if (!isConfigured() || userId == null) return List.of();
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
        try {
            return cb.executeSupplier(() -> {
                ResponseEntity<List<Bot>> r = restTemplate.exchange(
                        base() + "/api/internal/bots/by-user/" + userId,
                        HttpMethod.GET,
                        new HttpEntity<>(internalHeaders()),
                        new ParameterizedTypeReference<List<Bot>>() {});
                return (r.getStatusCode().is2xxSuccessful() && r.getBody() != null)
                        ? r.getBody() : List.<Bot>of();
            });
        } catch (Exception e) {
            log.warn("Error getBotsByUserId (or circuit open): {}", e.getMessage());
            return List.of();
        }
    }
}
