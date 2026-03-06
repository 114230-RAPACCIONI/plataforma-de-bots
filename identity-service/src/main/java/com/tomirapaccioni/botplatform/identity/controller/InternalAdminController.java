package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.admin.*;
import com.tomirapaccioni.botplatform.identity.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.identity.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.identity.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Endpoints internos para el panel de super admin.
 * Solo aceptan X-Internal-Key (llamados por admin-service).
 */
@RestController
@RequestMapping("/api/internal/admin")
@RequiredArgsConstructor
@Tag(name = "Admin interno", description = "Listados para super admin (X-Internal-Key)")
public class InternalAdminController {

    private final AdminQueryService adminQueryService;
    private final AdminCommandService adminCommandService;
    private final InternalKeyValidator internalKeyValidator;

    @GetMapping("/users")
    @Operation(summary = "Listar usuarios (paginado, filtros opcionales)")
    public ResponseEntity<?> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UserStatus status,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        Page<AdminUserSummaryDTO> result = adminQueryService.listUsers(pageable, email, status);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Detalle de usuario")
    public ResponseEntity<?> getUserDetail(
            @PathVariable Long userId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return adminQueryService.getUserDetail(userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/organizations")
    @Operation(summary = "Listar organizaciones (paginado)")
    public ResponseEntity<?> listOrganizations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        Page<AdminOrganizationSummaryDTO> result = adminQueryService.listOrganizations(pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/organizations/{organizationId}")
    @Operation(summary = "Detalle de organización")
    public ResponseEntity<?> getOrganizationDetail(
            @PathVariable Long organizationId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return adminQueryService.getOrganizationDetail(organizationId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/users/{userId}/status")
    @Operation(summary = "Cambiar estado del usuario (admin)")
    public ResponseEntity<?> setUserStatus(
            @PathVariable Long userId,
            @Valid @RequestBody AdminUserStatusRequestDTO body,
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
            adminCommandService.setUserStatus(adminUserId, userId, body.getStatus());
            return ResponseEntity.ok(Map.of("status", "ok", "userId", userId, "newStatus", body.getStatus().name()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/users/{userId}/verify-email")
    @Operation(summary = "Verificar email del usuario (admin)")
    public ResponseEntity<?> verifyEmailByAdmin(
            @PathVariable Long userId,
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
            adminCommandService.verifyEmailByAdmin(adminUserId, userId);
            return ResponseEntity.ok(Map.of("status", "ok", "userId", userId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/users/{userId}/reset-password")
    @Operation(summary = "Establecer nueva contraseña (admin)")
    public ResponseEntity<?> setPasswordByAdmin(
            @PathVariable Long userId,
            @Valid @RequestBody AdminResetPasswordRequestDTO body,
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
            adminCommandService.setPasswordByAdmin(adminUserId, userId, body.getNewPassword());
            return ResponseEntity.ok(Map.of("status", "ok", "userId", userId));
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
