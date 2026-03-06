package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.webhook.service.InternalWebhookDispatchRequest;
import com.tomirapaccioni.botplatform.webhook.service.InternalWebhookDispatchRequestParser;
import com.tomirapaccioni.botplatform.webhook.service.WebhookDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    private final InternalKeyValidator internalKeyValidator;
    private final InternalWebhookDispatchRequestParser requestParser;

    @PostMapping("/dispatch")
    public ResponseEntity<?> dispatch(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Object userIdObj = body.get("userId");
        Object eventObj = body.get("eventType");
        if (userIdObj == null || eventObj == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "userId and eventType required"));
        }
        try {
            InternalWebhookDispatchRequest req = requestParser.parse(body);
            deliveryService.dispatchEvent(req.userId(), req.eventType(), req.payload());
            return ResponseEntity.accepted().body(Map.of("status", "accepted", "eventType", req.eventType().name()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid eventType: " + e.getMessage()));
        }
    }
}
