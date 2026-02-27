package com.tomirapaccioni.botplatform.audit.application.service;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventRequestDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;
import com.tomirapaccioni.botplatform.audit.application.port.AuditExportRenderer;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import com.tomirapaccioni.botplatform.audit.infrastructure.persistence.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditEventRepository repository;
    private final AuditExportRenderer auditExportRenderer;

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

    public Page<AuditEventResponseDTO> findByUserId(Long userId, Instant fromDate, Instant toDate, int page, int size) {
        int safeSize = Math.min(Math.max(1, size), 200);
        Pageable pageable = PageRequest.of(Math.max(0, page), safeSize);
        Page<AuditEvent> events;
        if (fromDate != null && toDate != null) {
            events = repository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, fromDate, toDate, pageable);
        } else {
            events = repository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
        return events.map(AuditEventResponseDTO::from);
    }

    /**
     * Lista eventos para exportación (CSV/PDF/Excel). Mismo filtro por usuario y fechas, limitado a MAX_EXPORT_ROWS.
     */
    public List<AuditEventResponseDTO> findForExport(Long userId, Instant fromDate, Instant toDate) {
        int limit = MAX_EXPORT_ROWS;
        Pageable pageable = PageRequest.of(0, limit);
        Page<AuditEvent> events;
        if (fromDate != null && toDate != null) {
            events = repository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(userId, fromDate, toDate, pageable);
        } else {
            events = repository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        }
        return events.getContent().stream().map(AuditEventResponseDTO::from).collect(Collectors.toList());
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
