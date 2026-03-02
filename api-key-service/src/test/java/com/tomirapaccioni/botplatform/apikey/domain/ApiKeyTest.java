package com.tomirapaccioni.botplatform.apikey.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ApiKey Domain")
class ApiKeyTest {

    @Test
    @DisplayName("isValid - activa y no expirada retorna true")
    void isValid_activeNotExpired_returnsTrue() {
        ApiKey key = ApiKey.builder()
                .active(true)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        assertThat(key.isValid()).isTrue();
    }

    @Test
    @DisplayName("isValid - activa sin expiresAt retorna true")
    void isValid_activeNoExpiry_returnsTrue() {
        ApiKey key = ApiKey.builder()
                .active(true)
                .expiresAt(null)
                .build();
        assertThat(key.isValid()).isTrue();
    }

    @Test
    @DisplayName("isValid - inactiva retorna false")
    void isValid_inactive_returnsFalse() {
        ApiKey key = ApiKey.builder()
                .active(false)
                .expiresAt(null)
                .build();
        assertThat(key.isValid()).isFalse();
    }

    @Test
    @DisplayName("isValid - expirada retorna false")
    void isValid_expired_returnsFalse() {
        ApiKey key = ApiKey.builder()
                .active(true)
                .expiresAt(LocalDateTime.now().minusSeconds(1))
                .build();
        assertThat(key.isValid()).isFalse();
    }

    @Test
    @DisplayName("isBotSpecific - botId presente retorna true")
    void isBotSpecific_withBotId_returnsTrue() {
        ApiKey key = ApiKey.builder().botId("bot-123").build();
        assertThat(key.isBotSpecific()).isTrue();
    }

    @Test
    @DisplayName("isBotSpecific - botId null retorna false")
    void isBotSpecific_nullBotId_returnsFalse() {
        ApiKey key = ApiKey.builder().botId(null).build();
        assertThat(key.isBotSpecific()).isFalse();
    }

    @Test
    @DisplayName("isBotSpecific - botId vacío retorna false")
    void isBotSpecific_blankBotId_returnsFalse() {
        ApiKey key = ApiKey.builder().botId("   ").build();
        assertThat(key.isBotSpecific()).isFalse();
    }
}
