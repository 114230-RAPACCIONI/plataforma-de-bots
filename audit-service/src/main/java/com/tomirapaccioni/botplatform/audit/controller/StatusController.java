package com.tomirapaccioni.botplatform.audit.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoint de estado para monitoreo (Fase 8 – Enterprise Ready).
 * Público (sin JWT) para que load balancers y monitores puedan comprobar que el servicio está vivo.
 */
@RestController
@RequestMapping("/api/status")
@Tag(name = "Status", description = "Estado del servicio")
public class StatusController {

    @Value("${spring.application.name:audit-service}")
    private String serviceName;

    @Value("${app.status.version:0.1.0-SNAPSHOT}")
    private String version;

    @GetMapping
    @Operation(summary = "Estado del servicio")
    public ResponseEntity<Map<String, String>> status() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", serviceName,
                "version", version
        ));
    }
}
