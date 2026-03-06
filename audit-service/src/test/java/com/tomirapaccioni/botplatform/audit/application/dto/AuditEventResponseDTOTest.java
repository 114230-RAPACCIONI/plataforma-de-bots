package com.tomirapaccioni.botplatform.audit.application.dto;

import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AuditEventResponseDTO")
class AuditEventResponseDTOTest {

    @Test
    @DisplayName("from - evento completo -> mapea todos los campos")
    void from_completeEvent_mapsAllFields() {
        // Given
        Instant createdAt = Instant.parse("2026-03-02T10:00:00Z");
        AuditEvent event = AuditEvent.builder()
                .id(1L)
                .userId(10L)
                .action(AuditAction.login)
                .resourceType("bot")
                .resourceId("bot-123")
                .metadata("{\"ip\":\"1.2.3.4\"}")
                .ip("192.168.1.1")
                .createdAt(createdAt)
                .build();

        // When
        AuditEventResponseDTO dto = AuditEventResponseDTO.from(event);

        // Then
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getUserId()).isEqualTo(10L);
        assertThat(dto.getAction()).isEqualTo(AuditAction.login);
        assertThat(dto.getResourceType()).isEqualTo("bot");
        assertThat(dto.getResourceId()).isEqualTo("bot-123");
        assertThat(dto.getMetadata()).isEqualTo("{\"ip\":\"1.2.3.4\"}");
        assertThat(dto.getIp()).isEqualTo("192.168.1.1");
        assertThat(dto.getCreatedAt()).isEqualTo(createdAt);
    }

    @Test
    @DisplayName("from - evento con campos nulos")
    void from_eventWithNulls_handlesGracefully() {
        // Given
        AuditEvent event = AuditEvent.builder()
                .id(1L)
                .userId(1L)
                .action(AuditAction.create_bot)
                .resourceType(null)
                .resourceId(null)
                .metadata(null)
                .ip(null)
                .createdAt(Instant.now())
                .build();

        // When
        AuditEventResponseDTO dto = AuditEventResponseDTO.from(event);

        // Then
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getResourceType()).isNull();
        assertThat(dto.getResourceId()).isNull();
    }
}
