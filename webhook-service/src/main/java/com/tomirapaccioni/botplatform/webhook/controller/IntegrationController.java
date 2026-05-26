package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.dto.ActivateTemplateRequestDTO;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationConfigRequestDTO;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationConfigResponseDTO;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationTemplateResponseDTO;
import com.tomirapaccioni.botplatform.webhook.dto.UpdateIntegrationRequestDTO;
import com.tomirapaccioni.botplatform.webhook.service.IntegrationConfigService;
import com.tomirapaccioni.botplatform.webhook.service.IntegrationTemplateService;
import com.tomirapaccioni.botplatform.webhook.config.security.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * API para configurar integraciones externas (Zapier, etc.). Credenciales en config JSON por usuario; no hardcodear.
 */
@RestController
@RequestMapping("/api/webhooks/integrations")
@RequiredArgsConstructor
@Tag(name = "Integraciones", description = "Conectores Zapier y otros (URL y eventos por usuario)")
public class IntegrationController {

    private final IntegrationConfigService integrationConfigService;
    private final IntegrationTemplateService templateService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping
    @Operation(summary = "Listar integraciones del usuario")
    public ResponseEntity<List<IntegrationConfigResponseDTO>> list() {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<IntegrationConfigResponseDTO> list = integrationConfigService.findByUserId(userId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener integración por ID")
    public ResponseEntity<IntegrationConfigResponseDTO> getById(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return integrationConfigService.findByIdAndUserId(id, userId)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Crear integración (ej. Zapier)")
    public ResponseEntity<?> create(@Valid @RequestBody IntegrationConfigRequestDTO request) {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            IntegrationConfig created = integrationConfigService.create(
                    userId, request.getType(), request.getName(), request.getConfig());
            return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Actualizar integración (nombre, config, activo)")
    public ResponseEntity<?> update(@PathVariable Long id,
                                    @RequestBody(required = false) UpdateIntegrationRequestDTO request) {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            return integrationConfigService.update(
                            id, userId,
                            request != null ? request.getName() : null,
                            request != null ? request.getConfig() : null,
                            request != null ? request.getActive() : null)
                    .map(this::toResponse)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar integración")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return integrationConfigService.delete(id, userId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    // --- Marketplace: rutas alias (plan: GET /integrations/templates, POST /integrations/from-template/:id) ---

    @GetMapping("/templates")
    @Operation(summary = "Listar plantillas de integración disponibles (marketplace)")
    public ResponseEntity<List<IntegrationTemplateResponseDTO>> listTemplates() {
        return ResponseEntity.ok(templateService.listTemplates());
    }

    @GetMapping("/templates/{templateId}")
    @Operation(summary = "Obtener plantilla por ID")
    public ResponseEntity<IntegrationTemplateResponseDTO> getTemplate(@PathVariable Long templateId) {
        return templateService.getTemplateById(templateId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/from-template/{templateId}")
    @Operation(summary = "Activar plantilla: crear integración desde plantilla (marketplace)")
    public ResponseEntity<?> createFromTemplate(
            @PathVariable Long templateId,
            @Valid @RequestBody ActivateTemplateRequestDTO request) {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Optional<IntegrationConfig> created = templateService.createFromTemplate(templateId, userId, request);
        if (created.isEmpty()) return ResponseEntity.notFound().build();
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created.get()));
    }

    private IntegrationConfigResponseDTO toResponse(IntegrationConfig c) {
        String masked = maskConfigForResponse(c.getConfig());
        return IntegrationConfigResponseDTO.builder()
                .id(c.getId())
                .userId(c.getUserId())
                .type(c.getType())
                .name(c.getName())
                .active(c.getActive())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .configMasked(masked)
                .build();
    }

    /** Oculta el secret y trunca la URL en la respuesta. */
    private String maskConfigForResponse(String config) {
        if (config == null || config.isBlank()) return "{}";
        try {
            com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> map = om.readValue(config, java.util.Map.class);
            if (map.containsKey("secret")) map.put("secret", "***");
            if (map.containsKey("url")) {
                String url = map.get("url").toString();
                if (url.length() > 40) map.put("url", url.substring(0, 37) + "...");
            }
            return om.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }
}
