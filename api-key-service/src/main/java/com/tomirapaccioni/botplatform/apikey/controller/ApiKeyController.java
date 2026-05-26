package com.tomirapaccioni.botplatform.apikey.controller;

import com.tomirapaccioni.botplatform.apikey.application.dto.ApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyRequestDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.service.ApiKeyApplicationService;
import com.tomirapaccioni.botplatform.apikey.infrastructure.security.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/user/api-keys")
@RequiredArgsConstructor
@Tag(name = "API Keys", description = "CRUD de API Keys del usuario")
public class ApiKeyController {

    private final ApiKeyApplicationService service;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping
    @Operation(summary = "Listar API Keys (personales o de org según X-Organization-Id)")
    public ResponseEntity<List<ApiKeyResponseDTO>> getMyApiKeys(
            @RequestHeader(value = "X-Organization-Id", required = false) Long organizationId) {
        Optional<Long> userIdOpt = getCurrentUserId();
        if (userIdOpt.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Long userId = userIdOpt.get();
        List<ApiKeyResponseDTO> list = service.getUserApiKeys(userId, organizationId).stream()
                .map(ApiKeyResponseDTO::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{keyId}")
    @Operation(summary = "Obtener API Key por ID")
    public ResponseEntity<ApiKeyResponseDTO> getMyApiKey(@PathVariable Long keyId) {
        Optional<Long> userIdOpt = getCurrentUserId();
        if (userIdOpt.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Long userId = userIdOpt.get();
        return service.getApiKeyById(keyId, userId)
                .map(ApiKeyResponseDTO::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Crear API Key")
    public ResponseEntity<CreateApiKeyResponseDTO> createApiKey(@Valid @RequestBody CreateApiKeyRequestDTO request) {
        Optional<Long> userIdOpt = getCurrentUserId();
        if (userIdOpt.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Long userId = userIdOpt.get();
        CreateApiKeyResponseDTO response = service.createApiKey(userId, request.getBotId(), request.getName(), request.getOrganizationId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{keyId}")
    @Operation(summary = "Eliminar API Key")
    public ResponseEntity<Map<String, String>> deleteApiKey(@PathVariable Long keyId) {
        Optional<Long> userIdOpt = getCurrentUserId();
        if (userIdOpt.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Long userId = userIdOpt.get();
        boolean deleted = service.deleteApiKey(keyId, userId);
        if (deleted) return ResponseEntity.ok(Map.of("message", "API Key eliminada exitosamente"));
        return ResponseEntity.notFound().build();
    }

    @PostMapping("/{keyId}/regenerate")
    @Operation(summary = "Regenerar API Key")
    public ResponseEntity<CreateApiKeyResponseDTO> regenerateApiKey(@PathVariable Long keyId) {
        Optional<Long> userIdOpt = getCurrentUserId();
        if (userIdOpt.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Long userId = userIdOpt.get();
        CreateApiKeyResponseDTO response = service.regenerateApiKey(keyId, userId);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{keyId}/active")
    @Operation(summary = "Activar/Desactivar API Key")
    public ResponseEntity<?> setApiKeyActive(@PathVariable Long keyId, @RequestBody Map<String, Boolean> body) {
        Optional<Long> userIdOpt = getCurrentUserId();
        if (userIdOpt.isEmpty()) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Boolean active = body != null ? body.get("active") : null;
        if (active == null) return ResponseEntity.badRequest().body(Map.of("error", "El campo 'active' es requerido"));
        Long userId = userIdOpt.get();
        return service.setApiKeyActive(keyId, userId, active)
                .map(ApiKeyResponseDTO::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private Optional<Long> getCurrentUserId() {
        Long userId = currentUserProvider.getCurrentUserId();
        return userId != null ? Optional.of(userId) : Optional.empty();
    }
}
