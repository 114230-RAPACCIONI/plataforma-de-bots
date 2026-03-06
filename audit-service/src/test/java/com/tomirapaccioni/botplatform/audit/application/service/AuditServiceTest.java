package com.tomirapaccioni.botplatform.audit.application.service;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventRequestDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;
import com.tomirapaccioni.botplatform.audit.application.port.AuditExportRenderer;
import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import com.tomirapaccioni.botplatform.audit.infrastructure.persistence.AuditEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuditService")
class AuditServiceTest {

    @Mock
    private AuditEventRepository repository;

    @Mock
    private AuditExportRenderer auditExportRenderer;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private AuditService auditService;

    private AuditEventRequestDTO requestDto;
    private AuditEvent savedEvent;

    @BeforeEach
    void setUp() {
        requestDto = new AuditEventRequestDTO();
        requestDto.setUserId(1L);
        requestDto.setAction(AuditAction.create_bot);
        requestDto.setResourceType("bot");
        requestDto.setResourceId("bot-123");
        requestDto.setMetadata("{\"name\":\"MyBot\"}");
        requestDto.setIp("192.168.1.1");
        requestDto.setUserAgent("Mozilla/5.0");

        savedEvent = AuditEvent.builder()
                .id(1L)
                .userId(1L)
                .action(AuditAction.create_bot)
                .resourceType("bot")
                .resourceId("bot-123")
                .metadata("{\"name\":\"MyBot\"}")
                .ip("192.168.1.1")
                .userAgent("Mozilla/5.0")
                .createdAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("record - DTO válido -> persiste y devuelve evento")
    void record_validDto_returnsEvent() {
        // Given
        when(repository.save(any(AuditEvent.class))).thenReturn(savedEvent);

        // When
        AuditEvent result = auditService.record(requestDto);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getUserId()).isEqualTo(1L);
        assertThat(result.getAction()).isEqualTo(AuditAction.create_bot);

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(captor.capture());
        AuditEvent captured = captor.getValue();
        assertThat(captured.getResourceType()).isEqualTo("bot");
        assertThat(captured.getResourceId()).isEqualTo("bot-123");
    }

    @Test
    @DisplayName("record - sanitiza campos largos")
    void record_longFields_truncates() {
        // Given
        requestDto.setResourceType("a".repeat(100));
        requestDto.setMetadata("b".repeat(3000));
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        when(repository.save(captor.capture())).thenAnswer(inv -> {
            AuditEvent e = inv.getArgument(0);
            e.setId(1L);
            return e;
        });

        // When
        auditService.record(requestDto);

        // Then
        AuditEvent captured = captor.getValue();
        assertThat(captured.getResourceType()).hasSize(50);
        assertThat(captured.getMetadata()).hasSize(2000);
    }

    @Test
    @DisplayName("record - campos nulos")
    void record_nullFields_handlesGracefully() {
        // Given
        requestDto.setResourceType(null);
        requestDto.setResourceId(null);
        requestDto.setMetadata(null);
        requestDto.setIp(null);
        requestDto.setUserAgent(null);
        when(repository.save(any(AuditEvent.class))).thenReturn(savedEvent);

        // When
        AuditEvent result = auditService.record(requestDto);

        // Then
        assertThat(result).isNotNull();
        verify(repository).save(any(AuditEvent.class));
    }

    @Test
    @DisplayName("findByUserId - con fechas -> usa repository con rango")
    void findByUserId_withDates_usesDateRangeQuery() {
        // Given
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-01-31T23:59:59Z");
        Page<AuditEvent> page = new PageImpl<>(List.of(savedEvent));
        when(repository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(eq(1L), eq(from), eq(to), any(Pageable.class)))
                .thenReturn(page);

        // When
        Page<AuditEventResponseDTO> result = auditService.findByUserId(1L, from, to, 0, 10);

        // Then
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(1L);
        verify(repository).findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(eq(1L), eq(from), eq(to), any(Pageable.class));
        verify(repository, never()).findByUserIdOrderByCreatedAtDesc(anyLong(), any(Pageable.class));
    }

    @Test
    @DisplayName("findByUserId - sin fechas -> usa repository sin rango")
    void findByUserId_withoutDates_usesSimpleQuery() {
        // Given
        Page<AuditEvent> page = new PageImpl<>(List.of(savedEvent));
        when(repository.findByUserIdOrderByCreatedAtDesc(eq(1L), any(Pageable.class))).thenReturn(page);

        // When
        Page<AuditEventResponseDTO> result = auditService.findByUserId(1L, null, null, 0, 10);

        // Then
        assertThat(result.getContent()).hasSize(1);
        verify(repository).findByUserIdOrderByCreatedAtDesc(eq(1L), any(Pageable.class));
        verify(repository, never()).findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(anyLong(), any(), any(), any(Pageable.class));
    }

    @Test
    @DisplayName("findByUserId - limita pageSize a 200")
    void findByUserId_largeSize_limitsTo200() {
        // Given
        when(repository.findByUserIdOrderByCreatedAtDesc(eq(1L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        // When
        auditService.findByUserId(1L, null, null, 0, 500);

        // Then
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findByUserIdOrderByCreatedAtDesc(eq(1L), captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(200);
    }

    @Test
    @DisplayName("recordFromPlatformEvent - eventType null returns null")
    void recordFromPlatformEvent_nullEventType_returnsNull() {
        AuditEvent result = auditService.recordFromPlatformEvent(null, 1L, "ev-1", Map.of());
        assertThat(result).isNull();
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("recordFromPlatformEvent - eventType unmapped returns null")
    void recordFromPlatformEvent_unmappedEventType_returnsNull() {
        AuditEvent result = auditService.recordFromPlatformEvent("unknown.event", 1L, "ev-1", Map.of());
        assertThat(result).isNull();
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("recordFromPlatformEvent - subscription.updated records event")
    void recordFromPlatformEvent_subscriptionUpdated_recordsEvent() throws JsonProcessingException {
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"plan\":\"STARTER\"}");
        when(repository.save(any(AuditEvent.class))).thenReturn(savedEvent);

        AuditEvent result = auditService.recordFromPlatformEvent("subscription.updated", 1L, "ev-1", Map.of("plan", "STARTER"));

        assertThat(result).isNotNull();
        verify(repository).save(any(AuditEvent.class));
    }

    @Test
    @DisplayName("recordFromPlatformEvent - payload empty uses null metadata")
    void recordFromPlatformEvent_emptyPayload_metadataNull() {
        when(repository.save(any(AuditEvent.class))).thenReturn(savedEvent);

        auditService.recordFromPlatformEvent("payment.approved", 1L, "ev-2", Map.of());

        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getMetadata()).isNull();
    }

    @Test
    @DisplayName("recordFromPlatformEvent - JsonProcessingException falls back to toString")
    void recordFromPlatformEvent_jsonError_usesToString() throws JsonProcessingException {
        when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("bad") {});
        when(repository.save(any(AuditEvent.class))).thenReturn(savedEvent);

        auditService.recordFromPlatformEvent("message.responded", 1L, "ev-3", Map.of("key", "val"));

        verify(repository).save(any(AuditEvent.class));
    }

    @Test
    @DisplayName("exportAudit - delega al renderer")
    void exportAudit_delegatesToRenderer() {
        // Given
        when(repository.findByUserIdOrderByCreatedAtDesc(eq(1L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(savedEvent)));
        ExportResultDTO expected = new ExportResultDTO(
                "csv".getBytes(),
                "text/csv",
                "audit.csv"
        );
        when(auditExportRenderer.render(anyList(), eq("csv"))).thenReturn(expected);

        // When
        ExportResultDTO result = auditService.exportAudit(1L, null, null, "csv");

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).isEqualTo("text/csv");
        assertThat(result.getFilename()).isEqualTo("audit.csv");
        verify(auditExportRenderer).render(anyList(), eq("csv"));
    }
}
