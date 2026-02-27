package com.tomirapaccioni.botplatform.apikey.controller;

import com.tomirapaccioni.botplatform.apikey.application.dto.ApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyRequestDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.service.ApiKeyApplicationService;
import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import com.tomirapaccioni.botplatform.apikey.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user/api-keys")
@RequiredArgsConstructor
@Tag(name = "API Keys", description = "CRUD de API Keys del usuario")
public class ApiKeyController {

    private final ApiKeyApplicationService service;

    @GetMapping
    @Operation(summary = "Listar API Keys (personales o de org según X-Organization-Id)")
    public ResponseEntity<List<ApiKeyResponseDTO>> getMyApiKeys(
            @RequestHeader(value = "X-Organization-Id", required = false) Long organizationId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<ApiKeyResponseDTO> list = service.getUserApiKeys(userId, organizationId).stream()
                .map(ApiKeyResponseDTO::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{keyId}")
    @Operation(summary = "Obtener API Key por ID")
    public ResponseEntity<ApiKeyResponseDTO> getMyApiKey(@PathVariable Long keyId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return service.getApiKeyById(keyId, userId)
                .map(ApiKeyResponseDTO::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Crear API Key")
    public ResponseEntity<?> createApiKey(@Valid @RequestBody CreateApiKeyRequestDTO request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            CreateApiKeyResponseDTO response = service.createApiKey(userId, request.getBotId(), request.getName(), request.getOrganizationId());
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{keyId}")
    @Operation(summary = "Eliminar API Key")
    public ResponseEntity<Map<String, String>> deleteApiKey(@PathVariable Long keyId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean deleted = service.deleteApiKey(keyId, userId);
        if (deleted) return ResponseEntity.ok(Map.of("message", "API Key eliminada exitosamente"));
        return ResponseEntity.notFound().build();
    }

    @PostMapping("/{keyId}/regenerate")
    @Operation(summary = "Regenerar API Key")
    public ResponseEntity<?> regenerateApiKey(@PathVariable Long keyId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            CreateApiKeyResponseDTO response = service.regenerateApiKey(keyId, userId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PatchMapping("/{keyId}/active")
    @Operation(summary = "Activar/Desactivar API Key")
    public ResponseEntity<?> setApiKeyActive(@PathVariable Long keyId, @RequestBody Map<String, Boolean> body) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Boolean active = body != null ? body.get("active") : null;
        if (active == null) return ResponseEntity.badRequest().body(Map.of("error", "El campo 'active' es requerido"));
        return service.setApiKeyActive(keyId, userId, active)
                .map(ApiKeyResponseDTO::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
