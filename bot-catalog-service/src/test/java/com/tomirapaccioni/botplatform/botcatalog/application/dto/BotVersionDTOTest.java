package com.tomirapaccioni.botplatform.botcatalog.application.dto;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersionStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BotVersionDTO")
class BotVersionDTOTest {

    @Test
    @DisplayName("from - null retorna null")
    void from_null_returnsNull() {
        assertThat(BotVersionDTO.from(null)).isNull();
    }

    @Test
    @DisplayName("from - BotVersion mapea correctamente")
    void from_botVersion_mapsCorrectly() {
        LocalDateTime now = LocalDateTime.now();
        BotVersion v = BotVersion.builder()
                .id(1L)
                .botId("bot-1")
                .versionNumber(2)
                .status(BotVersionStatus.PUBLISHED)
                .createdAt(now)
                .build();

        BotVersionDTO dto = BotVersionDTO.from(v);

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getBotId()).isEqualTo("bot-1");
        assertThat(dto.getVersionNumber()).isEqualTo(2);
        assertThat(dto.getStatus()).isEqualTo(BotVersionStatus.PUBLISHED);
        assertThat(dto.getCreatedAt()).isEqualTo(now);
    }
}
