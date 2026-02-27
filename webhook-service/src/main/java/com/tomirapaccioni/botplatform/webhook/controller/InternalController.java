package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.application.service.WebhookDeliveryService;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Llamado por bot-runtime, subscription-service, etc. con X-Internal-Key para disparar eventos.
 * No bloquea: crea entregas PENDING y responde de inmediato.
 */
@Slf4j
@RestController
@RequestMapping("/api/internal/webhooks")
@RequiredArgsConstructor
public class InternalController {

    private final WebhookDeliveryService deliveryService;

    @Value("${app.internal.key:}")
    private String internalKey;

    @PostMapping("/dispatch")
    public ResponseEntity<?> dispatch(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Object userIdObj = body.get("userId");
        Object eventObj = body.get("eventType");
        Object payloadObj = body.get("payload");
        if (userIdObj == null || eventObj == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "userId and eventType required"));
        }
        try {
            Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : Long.parseLong(userIdObj.toString());
            WebhookEventType eventType = WebhookEventType.valueOf(eventObj.toString());
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = payloadObj instanceof Map ? (Map<String, Object>) payloadObj : Map.of();
            deliveryService.dispatchEvent(userId, eventType, payload);
            return ResponseEntity.accepted().body(Map.of("status", "accepted", "eventType", eventType.name()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid eventType: " + e.getMessage()));
        }
    }

    private boolean isValidKey(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
