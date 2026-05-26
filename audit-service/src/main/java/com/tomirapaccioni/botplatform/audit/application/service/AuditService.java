package com.tomirapaccioni.botplatform.audit.application.service;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventRequestDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;
import com.tomirapaccioni.botplatform.audit.application.port.AuditExportRenderer;
import com.tomirapaccioni.botplatform.audit.domain.AuditAction;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import com.tomirapaccioni.botplatform.audit.infrastructure.persistence.AuditEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEventRepository repository;
    private final AuditExportRenderer auditExportRenderer;
    private final ObjectMapper objectMapper;

    /** Máximo de filas en una exportación para no sobrecargar memoria. */
    public static final int MAX_EXPORT_ROWS = 10_000;

    @Transactional
    public AuditEvent record(AuditEventRequestDTO dto) {
        AuditEvent event = AuditEvent.builder()
                .userId(dto.getUserId())
                .action(dto.getAction())
                .resourceType(sanitize(dto.getResourceType(), 50))
                .resourceId(sanitize(dto.getResourceId(), 255))
                .metadata(sanitize(dto.getMetadata(), 2000))
                .ip(sanitize(dto.getIp(), 45))
                .userAgent(truncate(dto.getUserAgent(), 500))
                .build();
        event = repository.save(event);
        log.debug("Audit event recorded: id={}, userId={}, action={}", event.getId(), event.getUserId(), event.getAction());
        return event;
    }

    /**
     * Registra un evento de auditoría desde un evento del bus (subscription.updated, payment.approved, message.responded, etc.).
     */
    @Transactional
    public AuditEvent recordFromPlatformEvent(String eventType, Long userId, String eventId, Map<String, Object> payload) {
        AuditAction action = mapEventTypeToAction(eventType);
        if (action == null) {
            log.debug("Event type not mapped for audit: {}", eventType);
            return null;
        }
        String metadata = payload != null && !payload.isEmpty() ? truncateJsonPayload(payload) : null;
        AuditEventRequestDTO dto = new AuditEventRequestDTO();
        dto.setUserId(userId);
        dto.setAction(action);
        dto.setResourceType(eventType);
        dto.setResourceId(eventId);
        dto.setMetadata(metadata);
        return record(dto);
    }

    private static AuditAction mapEventTypeToAction(String eventType) {
        if (eventType == null) return null;
        return switch (eventType) {
            case "subscription.updated" -> AuditAction.subscription_updated;
            case "payment.approved" -> AuditAction.payment_approved;
            case "payment.failed" -> AuditAction.payment_failed;
            case "message.responded" -> AuditAction.message_responded;
            default -> null;
        };
    }

    private String truncateJsonPayload(Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            return truncate(json, 2000);
        } catch (JsonProcessingException e) {
            return truncate(payload.toString(), 2000);
        }
    }

    public Page<AuditEventResponseDTO> findByUserId(Long userId, Instant fromDate, Instant toDate, int page, int size) {
        int safeSize = Math.min(Math.max(1, size), 200);
        Pageable pageable = PageRequest.of(Math.max(0, page), safeSize);
        Page<AuditEvent> events = findEventsByUserIdAndDateRange(userId, fromDate, toDate, pageable);
        return events.map(AuditEventResponseDTO::from);
    }

    /**
     * Lista eventos para exportación (CSV/PDF/Excel). Mismo filtro por usuario y fechas, limitado a MAX_EXPORT_ROWS.
     */
    public List<AuditEventResponseDTO> findForExport(Long userId, Instant fromDate, Instant toDate) {
        Pageable pageable = PageRequest.of(0, MAX_EXPORT_ROWS);
        Page<AuditEvent> events = findEventsByUserIdAndDateRange(userId, fromDate, toDate, pageable);
        return events.getContent().stream().map(AuditEventResponseDTO::from).collect(Collectors.toList());
    }

    private Page<AuditEvent> findEventsByUserIdAndDateRange(Long userId, Instant fromDate, Instant toDate, Pageable pageable) {
        if (fromDate != null && toDate != null) {
            return repository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, fromDate, toDate, pageable);
        }
        return repository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
    }

    /**
     * Orquesta la exportación: obtiene datos y delega la generación del archivo al puerto (infrastructure).
     */
    public ExportResultDTO exportAudit(Long userId, Instant fromDate, Instant toDate, String format) {
        List<AuditEventResponseDTO> events = findForExport(userId, fromDate, toDate);
        return auditExportRenderer.render(events, format);
    }

    private static String sanitize(String value, int maxLen) {
        if (value == null) return null;
        return truncate(value.trim(), maxLen);
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
