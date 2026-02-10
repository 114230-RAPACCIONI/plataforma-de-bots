package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.bot.BotConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

    private final RestTemplate restTemplate;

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
        try {
            ResponseEntity<Bot> r = restTemplate.exchange(
                    base() + "/api/internal/bots/" + botId,
                    HttpMethod.GET,
                    new HttpEntity<>(internalHeaders()),
                    Bot.class);
            if (r.getStatusCode().is2xxSuccessful() && r.getBody() != null) return Optional.of(r.getBody());
        } catch (Exception e) {
            log.debug("Error getBotById: {}", e.getMessage());
        }
        return Optional.empty();
    }

    public boolean isBotActive(String botId) {
        if (!isConfigured() || botId == null) return false;
        try {
            ResponseEntity<Map> r = restTemplate.exchange(
                    base() + "/api/internal/bots/" + botId + "/active",
                    HttpMethod.GET,
                    new HttpEntity<>(internalHeaders()),
                    Map.class);
            if (r.getStatusCode().is2xxSuccessful() && r.getBody() != null)
                return Boolean.TRUE.equals(r.getBody().get("active"));
        } catch (Exception e) {
            log.debug("Error isBotActive: {}", e.getMessage());
        }
        return false;
    }

    public Optional<BotConfig> getBotConfig(String botId) {
        if (!isConfigured() || botId == null) return Optional.empty();
        try {
            ResponseEntity<BotConfig> r = restTemplate.exchange(
                    base() + "/api/internal/bots/" + botId + "/config",
                    HttpMethod.GET,
                    new HttpEntity<>(internalHeaders()),
                    BotConfig.class);
            if (r.getStatusCode().is2xxSuccessful() && r.getBody() != null) return Optional.of(r.getBody());
        } catch (Exception e) {
            log.debug("Error getBotConfig: {}", e.getMessage());
        }
        return Optional.empty();
    }

    public List<Bot> getBotsByUserId(Long userId) {
        if (!isConfigured() || userId == null) return List.of();
        try {
            ResponseEntity<List<Bot>> r = restTemplate.exchange(
                    base() + "/api/internal/bots/by-user/" + userId,
                    HttpMethod.GET,
                    new HttpEntity<>(internalHeaders()),
                    new ParameterizedTypeReference<List<Bot>>() {});
            if (r.getStatusCode().is2xxSuccessful() && r.getBody() != null) return r.getBody();
        } catch (Exception e) {
            log.warn("Error getBotsByUserId: {}", e.getMessage());
        }
        return List.of();
    }
}
