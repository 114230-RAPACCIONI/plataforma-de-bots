package com.tomirapaccioni.botplatform.audit.controller;

import com.tomirapaccioni.botplatform.audit.application.dto.AuditEventRequestDTO;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.audit.domain.AuditEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Ingest de eventos desde otros microservicios (X-Internal-Key).
 * Los servicios llaman aquí tras create_bot, update_bot, login, etc.
 */
@Slf4j
@RestController
@RequestMapping("/api/internal/audit")
@RequiredArgsConstructor
public class InternalAuditController {

    private final AuditService auditService;

    @Value("${app.internal.key:}")
    private String internalKey;

    @PostMapping("/events")
    public ResponseEntity<?> recordEvent(
            @RequestBody AuditEventRequestDTO dto,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        try {
            AuditEvent event = auditService.record(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", event.getId()));
        } catch (Exception e) {
            log.warn("Failed to record audit event: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private boolean isValidKey(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
