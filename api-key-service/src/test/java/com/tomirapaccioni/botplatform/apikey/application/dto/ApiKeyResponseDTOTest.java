package com.tomirapaccioni.botplatform.apikey.application.dto;

import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ApiKeyResponseDTO")
class ApiKeyResponseDTOTest {

    @Test
    @DisplayName("from - ApiKey null retorna null")
    void from_nullApiKey_returnsNull() {
        assertThat(ApiKeyResponseDTO.from(null)).isNull();
    }

    @Test
    @DisplayName("from - ApiKey válida mapea correctamente")
    void from_validApiKey_mapsCorrectly() {
        LocalDateTime now = LocalDateTime.now();
        ApiKey key = ApiKey.builder()
                .id(1L)
                .userId(10L)
                .botId("bot-1")
                .name("My Key")
                .active(true)
                .lastUsedAt(now)
                .expiresAt(now.plusDays(30))
                .createdAt(now)
                .updatedAt(now)
                .build();

        ApiKeyResponseDTO dto = ApiKeyResponseDTO.from(key);

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getUserId()).isEqualTo(10L);
        assertThat(dto.getBotId()).isEqualTo("bot-1");
        assertThat(dto.getName()).isEqualTo("My Key");
        assertThat(dto.getActive()).isTrue();
        assertThat(dto.getLastUsedAt()).isEqualTo(now);
        assertThat(dto.getExpiresAt()).isEqualTo(now.plusDays(30));
        assertThat(dto.getCreatedAt()).isEqualTo(now);
        assertThat(dto.getUpdatedAt()).isEqualTo(now);
    }
}
