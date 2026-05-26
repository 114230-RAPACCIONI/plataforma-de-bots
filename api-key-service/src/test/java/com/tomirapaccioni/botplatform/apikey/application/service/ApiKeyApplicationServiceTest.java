package com.tomirapaccioni.botplatform.apikey.application.service;

import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.ValidateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import com.tomirapaccioni.botplatform.apikey.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.apikey.infrastructure.integration.OrganizationClient;
import com.tomirapaccioni.botplatform.apikey.infrastructure.persistence.ApiKeyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ApiKeyApplicationService")
class ApiKeyApplicationServiceTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuditClient auditClient;
    @Mock
    private OrganizationClient organizationClient;

    @InjectMocks
    private ApiKeyApplicationService service;

    private static final Long USER_ID = 1L;
    private static final Long ORG_ID = 10L;
    private static final String BOT_ID = "bot-123";
    private static final String KEY_NAME = "My API Key";

    @BeforeEach
    void setUp() {
        when(organizationClient.isConfigured()).thenReturn(false);
    }

    // --- createApiKey ---

    @Test
    @DisplayName("createApiKey - nombre vacío lanza IllegalArgumentException")
    void createApiKey_blankName_throws() {
        assertThatThrownBy(() -> service.createApiKey(USER_ID, BOT_ID, "  ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El nombre de la API Key es requerido");
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    @DisplayName("createApiKey - nombre null lanza IllegalArgumentException")
    void createApiKey_nullName_throws() {
        assertThatThrownBy(() -> service.createApiKey(USER_ID, BOT_ID, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El nombre de la API Key es requerido");
    }

    @Test
    @DisplayName("createApiKey - sin permiso en org lanza SecurityException")
    void createApiKey_noPermissionInOrg_throws() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(false);

        assertThatThrownBy(() -> service.createApiKey(USER_ID, BOT_ID, KEY_NAME, ORG_ID))
                .isInstanceOf(SecurityException.class)
                .hasMessage("No tienes permiso para crear API keys en esta organización");
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    @DisplayName("createApiKey - personal (sin org) crea correctamente")
    void createApiKey_personal_createsSuccessfully() {
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-key");
        when(apiKeyRepository.existsByKeyHash("hashed-key")).thenReturn(false);
        ApiKey saved = ApiKey.builder()
                .id(100L)
                .userId(USER_ID)
                .organizationId(null)
                .botId(BOT_ID)
                .name(KEY_NAME)
                .keyHash("hashed-key")
                .active(true)
                .build();
        when(apiKeyRepository.save(any(ApiKey.class))).thenReturn(saved);

        CreateApiKeyResponseDTO result = service.createApiKey(USER_ID, BOT_ID, KEY_NAME, null);

        assertThat(result).isNotNull();
        assertThat(result.getKeyId()).isEqualTo(100L);
        assertThat(result.getName()).isEqualTo(KEY_NAME);
        assertThat(result.getApiKey()).startsWith("bp_");
        // bp_(3) + 8 hex prefix + "_"(1) + 24 hex suffix = 36 chars
        assertThat(result.getApiKey()).hasSize(36);
        assertThat(result.getApiKey()).matches("bp_[a-f0-9]{8}_[a-f0-9]{24}");

        ArgumentCaptor<ApiKey> captor = ArgumentCaptor.forClass(ApiKey.class);
        verify(apiKeyRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(captor.getValue().getOrganizationId()).isNull();
        assertThat(captor.getValue().getBotId()).isEqualTo(BOT_ID);
        assertThat(captor.getValue().getName()).isEqualTo(KEY_NAME);
        verify(auditClient).record(eq(USER_ID), eq("create_api_key"), eq("api_key"), eq("100"), eq(KEY_NAME));
    }

    @Test
    @DisplayName("createApiKey - con org y permiso crea correctamente")
    void createApiKey_withOrgAndPermission_createsSuccessfully() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-key");
        when(apiKeyRepository.existsByKeyHash("hashed-key")).thenReturn(false);
        ApiKey saved = ApiKey.builder().id(101L).userId(USER_ID).organizationId(ORG_ID).name(KEY_NAME).build();
        when(apiKeyRepository.save(any(ApiKey.class))).thenReturn(saved);

        CreateApiKeyResponseDTO result = service.createApiKey(USER_ID, BOT_ID, KEY_NAME, ORG_ID);

        assertThat(result.getKeyId()).isEqualTo(101L);
        verify(auditClient).record(eq(USER_ID), eq("create_api_key"), eq("api_key"), eq("101"), eq(KEY_NAME));
    }

    // --- validateApiKey ---

    @Test
    @DisplayName("validateApiKey - key null retorna empty")
    void validateApiKey_nullKey_returnsEmpty() {
        assertThat(service.validateApiKey(null)).isEmpty();
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    @DisplayName("validateApiKey - key vacía retorna empty")
    void validateApiKey_blankKey_returnsEmpty() {
        assertThat(service.validateApiKey("   ")).isEmpty();
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    @DisplayName("validateApiKey - key válida con prefix retorna DTO (lookup O(1))")
    void validateApiKey_validKey_returnsDto() {
        ApiKey apiKey = ApiKey.builder()
                .id(50L)
                .userId(USER_ID)
                .botId(BOT_ID)
                .keyPrefix("12345678")
                .keyHash("hash")
                .active(true)
                .expiresAt(null)
                .build();
        String rawKey = "bp_12345678_abcdef0123456789abcdef01";
        when(apiKeyRepository.findByKeyPrefix("12345678")).thenReturn(List.of(apiKey));
        when(passwordEncoder.matches(eq(rawKey), eq("hash"))).thenReturn(true);
        when(apiKeyRepository.save(any())).thenReturn(apiKey);

        Optional<ValidateApiKeyResponseDTO> result = service.validateApiKey(rawKey);

        assertThat(result).isPresent();
        assertThat(result.get().getUserId()).isEqualTo(USER_ID);
        assertThat(result.get().getBotId()).isEqualTo(BOT_ID);
        assertThat(result.get().getKeyId()).isEqualTo(50L);
        verify(apiKeyRepository).save(apiKey);
        // No debe haberse hecho findAll() (proteccion DoS)
        verify(apiKeyRepository, never()).findAll();
    }

    @Test
    @DisplayName("validateApiKey - key legacy sin prefix usa fallback")
    void validateApiKey_legacyKey_usesFallback() {
        ApiKey legacy = ApiKey.builder()
                .id(60L)
                .userId(USER_ID)
                .keyHash("legacy-hash")
                .active(true)
                .keyPrefix(null)
                .build();
        when(apiKeyRepository.findByKeyPrefixIsNull()).thenReturn(List.of(legacy));
        when(passwordEncoder.matches(eq("bp_legacykey"), eq("legacy-hash"))).thenReturn(true);
        when(apiKeyRepository.save(any())).thenReturn(legacy);

        Optional<ValidateApiKeyResponseDTO> result = service.validateApiKey("bp_legacykey");

        assertThat(result).isPresent();
        verify(apiKeyRepository, never()).findAll();
    }

    @Test
    @DisplayName("validateApiKey - key inválida retorna empty")
    void validateApiKey_invalidKey_returnsEmpty() {
        ApiKey apiKey = ApiKey.builder().id(50L).keyPrefix("00000000").keyHash("hash").active(true).build();
        when(apiKeyRepository.findByKeyPrefix("00000000")).thenReturn(List.of(apiKey));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

        assertThat(service.validateApiKey("bp_00000000_wrongwrongwrongwrongwrong")).isEmpty();
    }

    @Test
    @DisplayName("validateApiKey - key inactiva retorna empty")
    void validateApiKey_inactiveKey_returnsEmpty() {
        ApiKey apiKey = ApiKey.builder().id(50L).keyPrefix("11111111").keyHash("hash").active(false).build();
        when(apiKeyRepository.findByKeyPrefix("11111111")).thenReturn(List.of(apiKey));
        lenient().when(passwordEncoder.matches(anyString(), eq("hash"))).thenReturn(true);

        assertThat(service.validateApiKey("bp_11111111_inactiveinactiveinactive")).isEmpty();
    }

    // --- getUserApiKeys ---

    @Test
    @DisplayName("getUserApiKeys - sin org retorna personales")
    void getUserApiKeys_noOrg_returnsPersonal() {
        List<ApiKey> keys = List.of(ApiKey.builder().id(1L).userId(USER_ID).organizationId(null).build());
        when(apiKeyRepository.findByUserIdAndOrganizationIdIsNull(USER_ID)).thenReturn(keys);

        List<ApiKey> result = service.getUserApiKeys(USER_ID, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getOrganizationId()).isNull();
    }

    @Test
    @DisplayName("getUserApiKeys - con org sin identity retorna vacío")
    void getUserApiKeys_withOrgNoIdentity_returnsEmpty() {
        when(organizationClient.isConfigured()).thenReturn(false);

        List<ApiKey> result = service.getUserApiKeys(USER_ID, ORG_ID);

        assertThat(result).isEmpty();
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    @DisplayName("getUserApiKeys - con org sin rol retorna vacío")
    void getUserApiKeys_withOrgNoRole_returnsEmpty() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(false);

        List<ApiKey> result = service.getUserApiKeys(USER_ID, ORG_ID);

        assertThat(result).isEmpty();
        verifyNoInteractions(apiKeyRepository);
    }

    @Test
    @DisplayName("getUserApiKeys - con org y rol retorna keys de org")
    void getUserApiKeys_withOrgAndRole_returnsOrgKeys() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);
        List<ApiKey> keys = List.of(ApiKey.builder().id(1L).organizationId(ORG_ID).build());
        when(apiKeyRepository.findByOrganizationId(ORG_ID)).thenReturn(keys);

        List<ApiKey> result = service.getUserApiKeys(USER_ID, ORG_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getOrganizationId()).isEqualTo(ORG_ID);
    }

    // --- getApiKeyById ---

    @Test
    @DisplayName("getApiKeyById - no existe retorna empty")
    void getApiKeyById_notFound_returnsEmpty() {
        when(apiKeyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThat(service.getApiKeyById(999L, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("getApiKeyById - key personal del usuario retorna key")
    void getApiKeyById_personalOwned_returnsKey() {
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).organizationId(null).build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));

        assertThat(service.getApiKeyById(1L, USER_ID)).isPresent();
    }

    @Test
    @DisplayName("getApiKeyById - key personal de otro usuario retorna empty")
    void getApiKeyById_personalNotOwned_returnsEmpty() {
        ApiKey key = ApiKey.builder().id(1L).userId(999L).organizationId(null).build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));

        assertThat(service.getApiKeyById(1L, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("getApiKeyById - key de org con rol retorna key")
    void getApiKeyById_orgWithRole_returnsKey() {
        ApiKey key = ApiKey.builder().id(1L).userId(999L).organizationId(ORG_ID).build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);

        assertThat(service.getApiKeyById(1L, USER_ID)).isPresent();
    }

    // --- deleteApiKey ---

    @Test
    @DisplayName("deleteApiKey - no existe retorna false")
    void deleteApiKey_notFound_returnsFalse() {
        when(apiKeyRepository.findById(999L)).thenReturn(Optional.empty());

        boolean result = service.deleteApiKey(999L, USER_ID);

        assertThat(result).isFalse();
        verify(apiKeyRepository, never()).delete(any());
    }

    @Test
    @DisplayName("deleteApiKey - sin permiso retorna false")
    void deleteApiKey_noPermission_returnsFalse() {
        ApiKey key = ApiKey.builder().id(1L).userId(999L).organizationId(null).name("Key").build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));

        boolean result = service.deleteApiKey(1L, USER_ID);

        assertThat(result).isFalse();
        verify(apiKeyRepository, never()).delete(any());
    }

    @Test
    @DisplayName("deleteApiKey - con permiso elimina y audita")
    void deleteApiKey_withPermission_deletesAndAudits() {
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).organizationId(null).name("MyKey").build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));

        boolean result = service.deleteApiKey(1L, USER_ID);

        assertThat(result).isTrue();
        verify(apiKeyRepository).delete(key);
        verify(auditClient).record(eq(USER_ID), eq("delete_api_key"), eq("api_key"), eq("1"), eq("MyKey"));
    }

    // --- regenerateApiKey ---

    @Test
    @DisplayName("regenerateApiKey - no encontrada lanza IllegalArgumentException")
    void regenerateApiKey_notFound_throws() {
        when(apiKeyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.regenerateApiKey(999L, USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("API Key no encontrada");
    }

    @Test
    @DisplayName("regenerateApiKey - con permiso regenera y audita")
    void regenerateApiKey_withPermission_regeneratesAndAudits() {
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).organizationId(null).name("Key").keyHash("old").build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));
        when(passwordEncoder.encode(anyString())).thenReturn("new-hash");
        when(apiKeyRepository.save(any())).thenReturn(key);

        CreateApiKeyResponseDTO result = service.regenerateApiKey(1L, USER_ID);

        assertThat(result).isNotNull();
        assertThat(result.getKeyId()).isEqualTo(1L);
        assertThat(result.getApiKey()).startsWith("bp_");
        verify(apiKeyRepository).save(key);
        verify(auditClient).record(eq(USER_ID), eq("regenerate_api_key"), eq("api_key"), eq("1"), eq("Key"));
    }

    // --- setApiKeyActive ---

    @Test
    @DisplayName("setApiKeyActive - no encontrada retorna empty")
    void setApiKeyActive_notFound_returnsEmpty() {
        when(apiKeyRepository.findById(999L)).thenReturn(Optional.empty());

        assertThat(service.setApiKeyActive(999L, USER_ID, true)).isEmpty();
    }

    @Test
    @DisplayName("setApiKeyActive - con permiso actualiza")
    void setApiKeyActive_withPermission_updates() {
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).organizationId(null).active(true).build();
        when(apiKeyRepository.findById(1L)).thenReturn(Optional.of(key));
        when(apiKeyRepository.save(any())).thenReturn(key);

        Optional<ApiKey> result = service.setApiKeyActive(1L, USER_ID, false);

        assertThat(result).isPresent();
        assertThat(result.get().getActive()).isFalse();
        verify(apiKeyRepository).save(key);
    }

    // --- updateLastUsed ---

    @Test
    @DisplayName("updateLastUsed - actualiza lastUsedAt")
    void updateLastUsed_updatesTimestamp() {
        ApiKey key = ApiKey.builder().id(1L).lastUsedAt(null).build();
        when(apiKeyRepository.save(any())).thenReturn(key);

        service.updateLastUsed(key);

        verify(apiKeyRepository).save(key);
        assertThat(key.getLastUsedAt()).isNotNull();
    }

    // --- Métodos privados vía ReflectionTestUtils ---

    @Test
    @DisplayName("generateRawApiKey - genera key con prefix searchable")
    void generateRawApiKey_hasPrefixAndLength() {
        String[] parts = (String[]) ReflectionTestUtils.invokeMethod(service, "generateRawApiKey");

        assertThat(parts).hasSize(2);
        String raw = parts[0];
        String prefix = parts[1];
        assertThat(raw).startsWith("bp_");
        // bp_(3) + 8 hex prefix + "_"(1) + 24 hex suffix = 36 chars
        assertThat(raw).hasSize(36);
        assertThat(raw).matches("bp_[a-f0-9]{8}_[a-f0-9]{24}");
        assertThat(prefix).hasSize(8);
        assertThat(raw).contains("_" + prefix + "_");
    }

    @Test
    @DisplayName("validateCreateApiKeyRequest - nombre blank lanza IllegalArgumentException")
    void validateCreateApiKeyRequest_blankName_throws() {
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateCreateApiKeyRequest", "  ", USER_ID, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El nombre de la API Key es requerido");
    }
}
