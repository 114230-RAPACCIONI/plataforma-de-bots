package com.tomirapaccioni.botplatform.apikey.application.service;

import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.ValidateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import com.tomirapaccioni.botplatform.apikey.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.apikey.infrastructure.integration.OrganizationClient;
import com.tomirapaccioni.botplatform.apikey.infrastructure.persistence.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyApplicationService {

    private static final String API_KEY_PREFIX = "bp_";
    private final ApiKeyRepository apiKeyRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditClient auditClient;
    private final OrganizationClient organizationClient;

    @Transactional
    public CreateApiKeyResponseDTO createApiKey(Long userId, String botId, String name, Long organizationId) {
        validateCreateApiKeyRequest(name, userId, organizationId);
        String rawApiKey = generateRawApiKey();
        String keyHash = passwordEncoder.encode(rawApiKey);
        while (apiKeyRepository.existsByKeyHash(keyHash)) {
            rawApiKey = generateRawApiKey();
            keyHash = passwordEncoder.encode(rawApiKey);
        }
        ApiKey apiKey = ApiKey.builder()
                .userId(userId)
                .organizationId(organizationId)
                .botId(botId)
                .name(name)
                .keyHash(keyHash)
                .active(true)
                .build();
        ApiKey saved = apiKeyRepository.save(apiKey);
        auditClient.record(userId, "create_api_key", "api_key", String.valueOf(saved.getId()), name);
        return CreateApiKeyResponseDTO.builder()
                .apiKey(rawApiKey)
                .keyId(saved.getId())
                .name(saved.getName())
                .build();
    }

    private void validateCreateApiKeyRequest(String name, Long userId, Long organizationId) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("El nombre de la API Key es requerido");
        if (organizationId != null && (!organizationClient.isConfigured() || !organizationClient.hasRoleAtLeast(organizationId, userId, "MEMBER")))
            throw new SecurityException("No tienes permiso para crear API keys en esta organización");
    }

    private String generateRawApiKey() {
        return API_KEY_PREFIX + UUID.randomUUID().toString().replace("-", "");
    }

    public Optional<ValidateApiKeyResponseDTO> validateApiKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) return Optional.empty();
        List<ApiKey> all = apiKeyRepository.findAll();
        for (ApiKey key : all) {
            if (passwordEncoder.matches(rawKey, key.getKeyHash()) && key.isValid()) {
                updateLastUsed(key);
                return Optional.of(ValidateApiKeyResponseDTO.builder()
                        .userId(key.getUserId())
                        .botId(key.getBotId())
                        .keyId(key.getId())
                        .build());
            }
        }
        return Optional.empty();
    }

    public List<ApiKey> getUserApiKeys(Long userId, Long organizationId) {
        if (organizationId == null) return apiKeyRepository.findByUserIdAndOrganizationIdIsNull(userId);
        if (!organizationClient.isConfigured() || !organizationClient.hasRoleAtLeast(organizationId, userId, "VIEWER"))
            return List.of();
        return apiKeyRepository.findByOrganizationId(organizationId);
    }

    public List<ApiKey> getUserApiKeys(Long userId) {
        return getUserApiKeys(userId, null);
    }

    private boolean canEditApiKey(ApiKey key, Long userId) {
        if (userId == null) return false;
        if (key.getOrganizationId() == null) return userId.equals(key.getUserId());
        return organizationClient.isConfigured() && organizationClient.hasRoleAtLeast(key.getOrganizationId(), userId, "MEMBER");
    }

    public Optional<ApiKey> getApiKeyById(Long keyId, Long userId) {
        Optional<ApiKey> opt = apiKeyRepository.findById(keyId);
        if (opt.isEmpty()) return Optional.empty();
        ApiKey k = opt.get();
        if (k.getOrganizationId() == null) return k.getUserId().equals(userId) ? opt : Optional.empty();
        return organizationClient.isConfigured() && organizationClient.hasRoleAtLeast(k.getOrganizationId(), userId, "VIEWER") ? opt : Optional.empty();
    }

    @Transactional
    public boolean deleteApiKey(Long keyId, Long userId) {
        Optional<ApiKey> opt = getApiKeyById(keyId, userId);
        if (opt.isEmpty() || !canEditApiKey(opt.get(), userId)) return false;
        String name = opt.get().getName();
        auditClient.record(userId, "delete_api_key", "api_key", String.valueOf(keyId), name);
        apiKeyRepository.delete(opt.get());
        return true;
    }

    @Transactional
    public CreateApiKeyResponseDTO regenerateApiKey(Long keyId, Long userId) {
        ApiKey key = getApiKeyById(keyId, userId)
                .filter(k -> canEditApiKey(k, userId))
                .orElseThrow(() -> new IllegalArgumentException("API Key no encontrada"));
        String rawApiKey = generateRawApiKey();
        key.setKeyHash(passwordEncoder.encode(rawApiKey));
        key.setActive(true);
        key.setLastUsedAt(null);
        apiKeyRepository.save(key);
        auditClient.record(userId, "regenerate_api_key", "api_key", String.valueOf(keyId), key.getName());
        return CreateApiKeyResponseDTO.builder()
                .apiKey(rawApiKey)
                .keyId(key.getId())
                .name(key.getName())
                .build();
    }

    @Transactional
    public Optional<ApiKey> setApiKeyActive(Long keyId, Long userId, boolean active) {
        Optional<ApiKey> opt = getApiKeyById(keyId, userId);
        if (opt.isEmpty() || !canEditApiKey(opt.get(), userId)) return Optional.empty();
        ApiKey key = opt.get();
        key.setActive(active);
        return Optional.of(apiKeyRepository.save(key));
    }

    @Transactional
    public void updateLastUsed(ApiKey apiKey) {
        apiKey.setLastUsedAt(LocalDateTime.now());
        apiKeyRepository.save(apiKey);
    }
}
