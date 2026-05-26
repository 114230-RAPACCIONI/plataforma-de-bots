package com.tomirapaccioni.botplatform.audit.controller;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventResponseDTO;
import com.tomirapaccioni.botplatform.audit.application.dto.ExportResultDTO;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.audit.application.service.DateRangeService;
import com.tomirapaccioni.botplatform.audit.config.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;

/**
 * GET /api/audit — Lista eventos de auditoría del usuario autenticado.
 * Filtro por fecha; no expone datos sensibles (solo action, resourceType, resourceId, metadata sanitizado).
 */
@RestController
@RequestMapping("/api/audit")
@RequiredArgsConstructor
@Tag(name = "Auditoría", description = "Consulta de eventos de auditoría del usuario")
public class AuditController {

    private final AuditService auditService;
    private final CurrentUserProvider currentUserProvider;
    private final DateRangeService dateRangeService;

    @Value("${app.audit.default-page-size:50}")
    private int defaultPageSize;

    @GetMapping
    @Operation(summary = "Listar eventos de auditoría", description = "Solo eventos del usuario autenticado. Filtros opcionales: fromDate, toDate, page, size.")
    public ResponseEntity<Page<AuditEventResponseDTO>> getAuditEvents(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Integer size) {
        return currentUserProvider.getCurrentUserId()
                .map(userId -> {
                    Instant from = dateRangeService.toStartOfDayUtc(fromDate);
                    Instant to = dateRangeService.toEndOfDayUtc(toDate);
                    int pageSize = size != null ? size : defaultPageSize;
                    Page<AuditEventResponseDTO> events = auditService.findByUserId(userId, from, to, page, pageSize);
                    return ResponseEntity.ok(events);
                })
                .orElse(ResponseEntity.status(401).build());
    }

    @GetMapping("/export")
    @Operation(summary = "Exportar auditoría en CSV, PDF o Excel",
            description = "format=csv|pdf|xlsx. Filtros opcionales fromDate, toDate. Máximo " + AuditService.MAX_EXPORT_ROWS + " filas.")
    public ResponseEntity<?> exportAudit(
            @RequestParam(defaultValue = "csv") String format,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return currentUserProvider.getCurrentUserId()
                .map(userId -> {
                    Instant from = dateRangeService.toStartOfDayUtc(fromDate);
                    Instant to = dateRangeService.toEndOfDayUtc(toDate);
                    ExportResultDTO result = auditService.exportAudit(userId, from, to, format);
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(org.springframework.http.MediaType.parseMediaType(result.getContentType()));
                    headers.setContentDispositionFormData("attachment", result.getFilename());
                    headers.setContentLength(result.getContent().length);
                    return ResponseEntity.<Object>ok().headers(headers).body(result.getContent());
                })
                .orElse(ResponseEntity.status(401).build());
    }
}
