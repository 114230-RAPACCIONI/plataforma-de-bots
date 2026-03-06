package com.tomirapaccioni.botplatform.botcatalog.controller;

import com.tomirapaccioni.botplatform.botcatalog.application.dto.admin.AdminBotActiveRequestDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.botcatalog.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.botcatalog.config.InternalKeyValidator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/internal/admin")
@RequiredArgsConstructor
public class InternalAdminController {

    private final AdminQueryService adminQueryService;
    private final AdminCommandService adminCommandService;
    private final InternalKeyValidator internalKeyValidator;

    @GetMapping("/bots")
    public ResponseEntity<?> listBots(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Boolean active,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        Page<?> result = adminQueryService.listBots(pageable, userId, organizationId, active);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/bots/{botId}")
    public ResponseEntity<?> getBotDetail(
            @PathVariable String botId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return adminQueryService.getBotDetail(botId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/bots/{botId}/active")
    public ResponseEntity<?> setBotActiveByAdmin(
            @PathVariable String botId,
            @Valid @RequestBody AdminBotActiveRequestDTO body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Long adminUserId = parseAdminUserId(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required for audit"));
        }
        try {
            adminCommandService.setBotActiveByAdmin(adminUserId, botId, Boolean.TRUE.equals(body.getActive()));
            return ResponseEntity.ok(Map.of("status", "ok", "botId", botId, "active", body.getActive()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    private static Long parseAdminUserId(String header) {
        if (header == null || header.isBlank()) return null;
        try {
            return Long.parseLong(header.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
