package com.tomirapaccioni.botplatform.webhook.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.repository.IntegrationConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * CRUD y consulta de configuraciones de integraciones (Zapier, etc.). Config en JSON por org/user; no hardcodear.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationConfigService {

    private static final String TYPE_ZAPIER = "ZAPIER";
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final IntegrationConfigRepository repository;
    private final ObjectMapper objectMapper;

    public List<IntegrationConfig> findByUserId(Long userId) {
        if (userId == null) return List.of();
        return repository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public Optional<IntegrationConfig> findByIdAndUserId(Long id, Long userId) {
        if (id == null || userId == null) return Optional.empty();
        return repository.findById(id).filter(c -> c.getUserId().equals(userId));
    }

    /**
     * Integraciones activas del usuario para el tipo dado que incluyen el evento en su config.
     */
    public List<IntegrationConfig> findActiveByUserIdAndEvent(Long userId, String type, WebhookEventType eventType) {
        if (userId == null || type == null || eventType == null) return List.of();
        List<IntegrationConfig> all = repository.findByUserIdAndTypeAndActiveTrue(userId, type);
        List<IntegrationConfig> result = new ArrayList<>();
        String eventName = eventType.name();
        for (IntegrationConfig c : all) {
            if (configContainsEvent(c.getConfig(), eventName)) result.add(c);
        }
        return result;
    }

    @Transactional
    public IntegrationConfig create(Long userId, String type, String name, String configJson) {
        if (userId == null || type == null || configJson == null || configJson.isBlank()) {
            throw new IllegalArgumentException("userId, type y config son obligatorios");
        }
        validateConfigForType(type, configJson);
        IntegrationConfig config = IntegrationConfig.builder()
            .userId(userId)
            .type(type.toUpperCase())
            .name(name)
            .config(configJson.trim())
            .active(true)
            .build();
        return repository.save(config);
    }

    @Transactional
    public Optional<IntegrationConfig> update(Long id, Long userId, String name, String configJson, Boolean active) {
        return findByIdAndUserId(id, userId).map(c -> {
            if (name != null) c.setName(name);
            if (configJson != null && !configJson.isBlank()) {
                validateConfigForType(c.getType(), configJson);
                c.setConfig(configJson.trim());
            }
            if (active != null) c.setActive(active);
            return repository.save(c);
        });
    }

    @Transactional
    public boolean delete(Long id, Long userId) {
        if (!repository.existsByIdAndUserId(id, userId)) return false;
        repository.deleteById(id);
        return true;
    }

    /** Obtiene la URL del config JSON (para Zapier es el webhook URL). */
    public Optional<String> getUrlFromConfig(IntegrationConfig config) {
        if (config == null || config.getConfig() == null) return Optional.empty();
        try {
            Map<String, Object> map = objectMapper.readValue(config.getConfig(), MAP_TYPE);
            Object url = map.get("url");
            return url != null && !url.toString().isBlank() ? Optional.of(url.toString().trim()) : Optional.empty();
        } catch (Exception e) {
            log.warn("Invalid integration config JSON: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Obtiene el secret opcional del config (para firmar el payload). */
    public Optional<String> getSecretFromConfig(IntegrationConfig config) {
        if (config == null || config.getConfig() == null) return Optional.empty();
        try {
            Map<String, Object> map = objectMapper.readValue(config.getConfig(), MAP_TYPE);
            Object secret = map.get("secret");
            return secret != null && !secret.toString().isBlank() ? Optional.of(secret.toString()) : Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private boolean configContainsEvent(String configJson, String eventName) {
        if (configJson == null || eventName == null) return false;
        try {
            Map<String, Object> map = objectMapper.readValue(configJson, MAP_TYPE);
            Object events = map.get("events");
            if (events instanceof List) {
                return ((List<?>) events).stream()
                    .anyMatch(e -> eventName.equals(e != null ? e.toString() : null));
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private void validateConfigForType(String type, String configJson) {
        if (TYPE_ZAPIER.equalsIgnoreCase(type)) {
            try {
                Map<String, Object> map = objectMapper.readValue(configJson, MAP_TYPE);
                if (map.get("url") == null || map.get("url").toString().isBlank()) {
                    throw new IllegalArgumentException("Zapier config debe incluir 'url'");
                }
                if (map.get("events") == null || !(map.get("events") instanceof List) || ((List<?>) map.get("events")).isEmpty()) {
                    throw new IllegalArgumentException("Zapier config debe incluir 'events' (array no vacío)");
                }
            } catch (IllegalArgumentException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalArgumentException("Config JSON inválido: " + e.getMessage());
            }
        }
    }
}
