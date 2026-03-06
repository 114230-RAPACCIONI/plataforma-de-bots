package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.domain.IntegrationConfig;
import com.tomirapaccioni.botplatform.webhook.dto.ActivateTemplateRequestDTO;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationConfigResponseDTO;
import com.tomirapaccioni.botplatform.webhook.dto.IntegrationTemplateResponseDTO;
import com.tomirapaccioni.botplatform.webhook.config.security.CurrentUserProvider;
import com.tomirapaccioni.botplatform.webhook.service.IntegrationTemplateService;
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
 * API del marketplace de integraciones: plantillas y activación.
 */
@RestController
@RequestMapping("/api/webhooks/integration-templates")
@RequiredArgsConstructor
@Tag(name = "Marketplace", description = "Plantillas de integración y activación")
public class IntegrationTemplateController {

    private final IntegrationTemplateService templateService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping
    @Operation(summary = "Listar plantillas de integración disponibles")
    public ResponseEntity<List<IntegrationTemplateResponseDTO>> listTemplates() {
        return ResponseEntity.ok(templateService.listTemplates());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener plantilla por ID")
    public ResponseEntity<IntegrationTemplateResponseDTO> getTemplate(@PathVariable Long id) {
        return templateService.getTemplateById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{templateId}/activate")
    @Operation(summary = "Activar plantilla: crear integración desde plantilla")
    public ResponseEntity<?> activateTemplate(
            @PathVariable Long templateId,
            @Valid @RequestBody ActivateTemplateRequestDTO request) {
        Long userId = currentUserProvider.getCurrentUserId().orElse(null);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            return templateService.createFromTemplate(templateId, userId, request)
                    .map(this::toIntegrationResponse)
                    .map(c -> ResponseEntity.status(HttpStatus.CREATED).body(c))
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    private IntegrationConfigResponseDTO toIntegrationResponse(IntegrationConfig c) {
        String masked = maskConfig(c.getConfig());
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

    private String maskConfig(String config) {
        if (config == null || config.isBlank()) return "{}";
        try {
            com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
            @SuppressWarnings("unchecked")
            Map<String, Object> map = om.readValue(config, Map.class);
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
