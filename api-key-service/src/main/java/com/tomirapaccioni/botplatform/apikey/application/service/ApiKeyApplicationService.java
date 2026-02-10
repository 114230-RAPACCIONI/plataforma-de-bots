package com.tomirapaccioni.botplatform.apikey.application.service;

import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.ValidateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import com.tomirapaccioni.botplatform.apikey.infrastructure.persistence.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(10);

    @Transactional
    public CreateApiKeyResponseDTO createApiKey(Long userId, String botId, String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("El nombre de la API Key es requerido");
        String rawApiKey = API_KEY_PREFIX + UUID.randomUUID().toString().replace("-", "");
        String keyHash = passwordEncoder.encode(rawApiKey);
        if (apiKeyRepository.existsByKeyHash(keyHash)) return createApiKey(userId, botId, name);
        ApiKey apiKey = ApiKey.builder()
                .userId(userId)
                .botId(botId)
                .name(name)
                .keyHash(keyHash)
                .active(true)
                .build();
        ApiKey saved = apiKeyRepository.save(apiKey);
        return CreateApiKeyResponseDTO.builder()
                .apiKey(rawApiKey)
                .keyId(saved.getId())
                .name(saved.getName())
                .build();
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

    public List<ApiKey> getUserApiKeys(Long userId) {
        return apiKeyRepository.findByUserId(userId);
    }

    public Optional<ApiKey> getApiKeyById(Long keyId, Long userId) {
        return apiKeyRepository.findById(keyId)
                .filter(k -> k.getUserId().equals(userId));
    }

    @Transactional
    public boolean deleteApiKey(Long keyId, Long userId) {
        Optional<ApiKey> opt = apiKeyRepository.findById(keyId);
        if (opt.isEmpty() || !opt.get().getUserId().equals(userId)) return false;
        apiKeyRepository.delete(opt.get());
        return true;
    }

    @Transactional
    public CreateApiKeyResponseDTO regenerateApiKey(Long keyId, Long userId) {
        ApiKey key = apiKeyRepository.findById(keyId)
                .filter(k -> k.getUserId().equals(userId))
                .orElseThrow(() -> new IllegalArgumentException("API Key no encontrada"));
        String rawApiKey = API_KEY_PREFIX + UUID.randomUUID().toString().replace("-", "");
        key.setKeyHash(passwordEncoder.encode(rawApiKey));
        key.setActive(true);
        key.setLastUsedAt(null);
        apiKeyRepository.save(key);
        return CreateApiKeyResponseDTO.builder()
                .apiKey(rawApiKey)
                .keyId(key.getId())
                .name(key.getName())
                .build();
    }

    @Transactional
    public Optional<ApiKey> setApiKeyActive(Long keyId, Long userId, boolean active) {
        Optional<ApiKey> opt = getApiKeyById(keyId, userId);
        if (opt.isEmpty()) return Optional.empty();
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
