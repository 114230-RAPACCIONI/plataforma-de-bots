package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.application.dto.CreateWebhookRequestDTO;
import com.tomirapaccioni.botplatform.webhook.application.dto.WebhookEndpointResponseDTO;
import com.tomirapaccioni.botplatform.webhook.application.service.WebhookDeliveryService;
import com.tomirapaccioni.botplatform.webhook.application.service.WebhookEndpointService;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
@Tag(name = "Webhooks", description = "Configuración de endpoints para eventos")
public class WebhookController {

    private final WebhookEndpointService endpointService;
    private final WebhookDeliveryService deliveryService;

    @PostMapping
    @Operation(summary = "Crear webhook")
    public ResponseEntity<WebhookEndpointResponseDTO> create(@Valid @RequestBody CreateWebhookRequestDTO request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            WebhookEndpoint endpoint = endpointService.create(
                    userId, request.getUrl(), request.getSecret(), request.getEvents());
            return ResponseEntity.status(HttpStatus.CREATED).body(WebhookEndpointResponseDTO.from(endpoint, true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping
    @Operation(summary = "Listar webhooks del usuario")
    public ResponseEntity<List<WebhookEndpointResponseDTO>> list() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<WebhookEndpointResponseDTO> list = endpointService.findByUserId(userId).stream()
                .map(e -> WebhookEndpointResponseDTO.from(e, false))
                .collect(Collectors.toList());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener webhook por ID")
    public ResponseEntity<WebhookEndpointResponseDTO> getById(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return endpointService.findByIdAndUserId(id, userId)
                .map(e -> WebhookEndpointResponseDTO.from(e, false))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar webhook")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return endpointService.deleteByIdAndUserId(id, userId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

    @GetMapping("/{id}/deliveries")
    @Operation(summary = "Últimas entregas del webhook")
    public ResponseEntity<?> getDeliveries(@PathVariable Long id, @RequestParam(defaultValue = "20") int limit) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (endpointService.findByIdAndUserId(id, userId).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(deliveryService.getDeliveriesByEndpointId(id, limit));
    }

    @PostMapping("/deliveries/{deliveryId}/retry")
    @Operation(summary = "Reintentar envío de una entrega fallida")
    public ResponseEntity<?> retryDelivery(@PathVariable Long deliveryId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean ok = deliveryService.retryDelivery(deliveryId, userId);
        if (!ok) return ResponseEntity.notFound().build();
        return ResponseEntity.accepted().body(Map.of("status", "accepted", "message", "Reintento programado"));
    }
}
