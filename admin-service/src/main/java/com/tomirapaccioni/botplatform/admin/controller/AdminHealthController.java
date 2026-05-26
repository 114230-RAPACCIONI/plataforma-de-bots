package com.tomirapaccioni.botplatform.admin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Salud y overview del panel de administración.
 * La autorización (ROLE_SUPER_ADMIN) se aplica en el gateway.
 */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin", description = "Super Admin - health and overview")
public class AdminHealthController {

    @GetMapping("/health")
    @Operation(summary = "Health del admin-service")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "admin-service"));
    }

    @GetMapping("/overview")
    @Operation(summary = "Resumen para dashboard (stub)")
    public ResponseEntity<Map<String, Object>> overview() {
        return ResponseEntity.ok(Map.of(
                "users", 0,
                "organizations", 0,
                "subscriptions", 0,
                "bots", 0,
                "message", "Overview stub; implementar agregación en Fase 3"
        ));
    }
}
