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
    /** Longitud del segmento searchable que va antes del hash secreto. */
    private static final int KEY_PREFIX_HEX_LENGTH = 8;

    private final ApiKeyRepository apiKeyRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditClient auditClient;
    private final OrganizationClient organizationClient;

    @Transactional
    public CreateApiKeyResponseDTO createApiKey(Long userId, String botId, String name, Long organizationId) {
        validateCreateApiKeyRequest(name, userId, organizationId);
        String[] parts = generateRawApiKey();
        String rawApiKey = parts[0];
        String keyPrefix = parts[1];
        String keyHash = passwordEncoder.encode(rawApiKey);
        while (apiKeyRepository.existsByKeyHash(keyHash)) {
            parts = generateRawApiKey();
            rawApiKey = parts[0];
            keyPrefix = parts[1];
            keyHash = passwordEncoder.encode(rawApiKey);
        }
        ApiKey apiKey = ApiKey.builder()
                .userId(userId)
                .organizationId(organizationId)
                .botId(botId)
                .name(name)
                .keyPrefix(keyPrefix)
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

    /**
     * Genera una API key con el formato {@code bp_<8-hex-prefix>_<rest>}.
     * Devuelve [rawKey, prefix].
     */
    private String[] generateRawApiKey() {
        String body = UUID.randomUUID().toString().replace("-", "");
        String prefix = body.substring(0, KEY_PREFIX_HEX_LENGTH);
        String rawKey = API_KEY_PREFIX + prefix + "_" + body.substring(KEY_PREFIX_HEX_LENGTH);
        return new String[] { rawKey, prefix };
    }

    /**
     * Extrae el prefix searchable de una raw key. Retorna null si la key
     * no respeta el formato nuevo (key legacy sin prefix).
     */
    private String extractKeyPrefix(String rawKey) {
        if (rawKey == null || !rawKey.startsWith(API_KEY_PREFIX)) return null;
        String afterPrefix = rawKey.substring(API_KEY_PREFIX.length());
        int sep = afterPrefix.indexOf('_');
        if (sep != KEY_PREFIX_HEX_LENGTH) return null;
        return afterPrefix.substring(0, sep);
    }

    /**
     * Valida una API key.
     * <p>
     * Implementacion segura contra DoS: lookup O(1) por {@code key_prefix} indexado,
     * luego un unico {@code BCrypt.matches}. Si la key no tiene formato nuevo,
     * fallback al modo legacy (compatibilidad con keys creadas antes del refactor).
     */
    public Optional<ValidateApiKeyResponseDTO> validateApiKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) return Optional.empty();

        String keyPrefix = extractKeyPrefix(rawKey);
        List<ApiKey> candidates;
        if (keyPrefix != null) {
            candidates = apiKeyRepository.findByKeyPrefix(keyPrefix);
        } else {
            // Compatibilidad con API keys creadas antes de este refactor.
            log.warn("Validacion de API key legacy sin prefix; revisar migracion.");
            candidates = apiKeyRepository.findByKeyPrefixIsNull();
        }

        for (ApiKey key : candidates) {
            if (key.isValid() && passwordEncoder.matches(rawKey, key.getKeyHash())) {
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
        String[] parts = generateRawApiKey();
        String rawApiKey = parts[0];
        String keyPrefix = parts[1];
        key.setKeyPrefix(keyPrefix);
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
