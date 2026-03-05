package com.tomirapaccioni.botplatform.automation.controller;

import com.tomirapaccioni.botplatform.automation.application.dto.AutomationExecutionResponse;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationRuleRequest;
import com.tomirapaccioni.botplatform.automation.application.dto.AutomationRuleResponse;
import com.tomirapaccioni.botplatform.automation.application.service.AutomationRuleService;
import com.tomirapaccioni.botplatform.automation.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * API REST para CRUD de reglas de automatización y listado de ejecuciones.
 */
@RestController
@RequestMapping("/api/automation")
@RequiredArgsConstructor
@Tag(name = "Automation", description = "Reglas de automatización (trigger + acciones)")
public class AutomationController {

    private final AutomationRuleService ruleService;

    @GetMapping("/rules")
    @Operation(summary = "Listar reglas del usuario")
    public ResponseEntity<?> listRules() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        List<AutomationRuleResponse> rules = ruleService.listByUserId(userId);
        return ResponseEntity.ok(rules);
    }

    @GetMapping("/rules/{id}")
    @Operation(summary = "Obtener una regla por ID")
    public ResponseEntity<?> getRule(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        return ruleService.getByIdAndUserId(id, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/rules")
    @Operation(summary = "Crear una regla")
    public ResponseEntity<?> createRule(@Valid @RequestBody AutomationRuleRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        AutomationRuleResponse created = ruleService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/rules/{id}")
    @Operation(summary = "Actualizar una regla (o activar/desactivar)")
    public ResponseEntity<?> updateRule(@PathVariable Long id, @Valid @RequestBody AutomationRuleRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        return ruleService.update(id, userId, request)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/rules/{id}")
    @Operation(summary = "Eliminar una regla")
    public ResponseEntity<?> deleteRule(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        return ruleService.delete(id, userId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @GetMapping("/rules/{id}/executions")
    @Operation(summary = "Listar últimas ejecuciones de una regla (debug)")
    public ResponseEntity<?> listExecutions(@PathVariable Long id, @RequestParam(defaultValue = "20") int limit) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        List<AutomationExecutionResponse> executions = ruleService.listExecutionsByRuleId(id, userId, Math.min(limit, 100));
        return ResponseEntity.ok(executions);
    }
}
