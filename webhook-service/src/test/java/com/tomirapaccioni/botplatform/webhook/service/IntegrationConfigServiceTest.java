package com.tomirapaccioni.botplatform.webhook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.repository.IntegrationConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("IntegrationConfigService")
class IntegrationConfigServiceTest {

    @Mock
    private IntegrationConfigRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private IntegrationConfigService service;

    @BeforeEach
    void setUp() {
        service = new IntegrationConfigService(repository, objectMapper);
    }

    @Test
    @DisplayName("findByUserId - userId null returns empty")
    void findByUserId_null_returnsEmpty() {
        assertThat(service.findByUserId(null)).isEmpty();
        verify(repository, never()).findByUserIdOrderByCreatedAtDesc(any());
    }

    @Test
    @DisplayName("findByUserId - ok returns list")
    void findByUserId_ok_returnsList() {
        IntegrationConfig c = IntegrationConfig.builder().id(1L).userId(10L).type("ZAPIER").build();
        when(repository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(c));
        assertThat(service.findByUserId(10L)).hasSize(1).first().extracting(IntegrationConfig::getType).isEqualTo("ZAPIER");
    }

    @Test
    @DisplayName("findByIdAndUserId - id null returns empty")
    void findByIdAndUserId_idNull_returnsEmpty() {
        assertThat(service.findByIdAndUserId(null, 10L)).isEmpty();
    }

    @Test
    @DisplayName("findByIdAndUserId - userId null returns empty")
    void findByIdAndUserId_userIdNull_returnsEmpty() {
        assertThat(service.findByIdAndUserId(1L, null)).isEmpty();
    }

    @Test
    @DisplayName("create - config blank throws")
    void create_configBlank_throws() {
        assertThatThrownBy(() -> service.create(10L, "ZAPIER", "name", "   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("obligatorios");
    }

    @Test
    @DisplayName("create - Zapier valid config saves")
    void create_zapierValid_saves() {
        String config = "{\"url\":\"https://hooks.zapier.com/1\",\"events\":[\"bot_published\"]}";
        IntegrationConfig saved = IntegrationConfig.builder().id(1L).userId(10L).type("ZAPIER").config(config).build();
        when(repository.save(any(IntegrationConfig.class))).thenReturn(saved);
        IntegrationConfig result = service.create(10L, "ZAPIER", "My Zap", config);
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getType()).isEqualTo("ZAPIER");
    }

    @Test
    @DisplayName("create - Zapier missing url throws")
    void create_zapierMissingUrl_throws() {
        String config = "{\"events\":[\"bot_published\"]}";
        assertThatThrownBy(() -> service.create(10L, "ZAPIER", "name", config))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("url");
    }

    @Test
    @DisplayName("getUrlFromConfig - valid JSON returns url")
    void getUrlFromConfig_valid_returnsUrl() {
        IntegrationConfig c = IntegrationConfig.builder()
                .config("{\"url\":\"https://example.com\",\"events\":[]}")
                .build();
        assertThat(service.getUrlFromConfig(c)).contains("https://example.com");
    }

    @Test
    @DisplayName("getUrlFromConfig - config null returns empty")
    void getUrlFromConfig_null_returnsEmpty() {
        assertThat(service.getUrlFromConfig(null)).isEmpty();
    }

    @Test
    @DisplayName("getUrlFromConfig - invalid JSON returns empty")
    void getUrlFromConfig_invalidJson_returnsEmpty() {
        IntegrationConfig c = IntegrationConfig.builder().config("not-json").build();
        assertThat(service.getUrlFromConfig(c)).isEmpty();
    }

    @Test
    @DisplayName("getUrlFromConfig - url blank returns empty")
    void getUrlFromConfig_urlBlank_returnsEmpty() {
        IntegrationConfig c = IntegrationConfig.builder().config("{\"url\":\"  \",\"events\":[]}").build();
        assertThat(service.getUrlFromConfig(c)).isEmpty();
    }

    @Test
    @DisplayName("getSecretFromConfig - valid JSON returns secret")
    void getSecretFromConfig_valid_returnsSecret() {
        IntegrationConfig c = IntegrationConfig.builder()
                .config("{\"url\":\"https://x.com\",\"secret\":\"my-secret\"}")
                .build();
        assertThat(service.getSecretFromConfig(c)).contains("my-secret");
    }

    @Test
    @DisplayName("getSecretFromConfig - config null returns empty")
    void getSecretFromConfig_null_returnsEmpty() {
        assertThat(service.getSecretFromConfig(null)).isEmpty();
    }

    @Test
    @DisplayName("delete - not exists returns false")
    void delete_notExists_returnsFalse() {
        when(repository.existsByIdAndUserId(1L, 10L)).thenReturn(false);
        assertThat(service.delete(1L, 10L)).isFalse();
        verify(repository, never()).deleteById(any());
    }

    @Test
    @DisplayName("findActiveByUserIdAndEvent - null params returns empty")
    void findActiveByUserIdAndEvent_nullParams_returnsEmpty() {
        assertThat(service.findActiveByUserIdAndEvent(null, "ZAPIER", WebhookEventType.bot_published)).isEmpty();
        assertThat(service.findActiveByUserIdAndEvent(10L, null, WebhookEventType.bot_published)).isEmpty();
        assertThat(service.findActiveByUserIdAndEvent(10L, "ZAPIER", null)).isEmpty();
    }

    @Test
    @DisplayName("findActiveByUserIdAndEvent - config contains event returns config")
    void findActiveByUserIdAndEvent_configContainsEvent_returnsConfig() {
        IntegrationConfig c = IntegrationConfig.builder()
                .id(1L).userId(10L).type("ZAPIER")
                .config("{\"url\":\"https://x.com\",\"events\":[\"bot_published\",\"message_processed\"]}")
                .active(true).build();
        when(repository.findByUserIdAndTypeAndActiveTrue(10L, "ZAPIER")).thenReturn(List.of(c));
        List<IntegrationConfig> result = service.findActiveByUserIdAndEvent(10L, "ZAPIER", WebhookEventType.bot_published);
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("update - found updates and returns")
    void update_found_updatesAndReturns() {
        IntegrationConfig existing = IntegrationConfig.builder().id(1L).userId(10L).type("ZAPIER").name("Old").config("{\"url\":\"https://x.com\",\"events\":[\"bot_published\"]}").build();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(IntegrationConfig.class))).thenAnswer(i -> i.getArgument(0));
        String config = "{\"url\":\"https://hooks.zapier.com/2\",\"events\":[\"message_processed\"]}";
        Optional<IntegrationConfig> result = service.update(1L, 10L, "New Name", config, null);
        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("New Name");
    }

    @Test
    @DisplayName("delete - exists returns true")
    void delete_exists_returnsTrue() {
        when(repository.existsByIdAndUserId(1L, 10L)).thenReturn(true);
        assertThat(service.delete(1L, 10L)).isTrue();
        verify(repository).deleteById(1L);
    }
}
