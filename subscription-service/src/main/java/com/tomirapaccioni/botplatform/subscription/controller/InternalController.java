package com.tomirapaccioni.botplatform.subscription.controller;

import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
public class InternalController {

    private final SubscriptionApplicationService service;

    @Value("${app.internal.key:}")
    private String internalKey;

    @PostMapping("/on-payment-approved")
    public ResponseEntity<?> onPaymentApproved(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid X-Internal-Key"));
        Object userIdObj = body.get("userId");
        Object planObj = body.get("plan");
        Object externalIdObj = body.get("externalPaymentId");
        if (userIdObj == null || planObj == null) return ResponseEntity.badRequest().body(Map.of("error", "userId and plan required"));
        try {
            Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : Long.parseLong(userIdObj.toString());
            SubscriptionPlan plan = SubscriptionPlan.valueOf(planObj.toString());
            String externalId = externalIdObj != null ? externalIdObj.toString() : null;
            Subscription sub = service.activateSubscriptionAfterPayment(userId, plan, externalId);
            log.info("Suscripción activada: userId={}, plan={}", userId, plan);
            return ResponseEntity.ok(Map.of("status", "ok", "subscriptionId", sub.getId()));
        } catch (Exception e) {
            log.error("Error on-payment-approved: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/on-payment-failed")
    public ResponseEntity<?> onPaymentFailed(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid X-Internal-Key"));
        Object userIdObj = body.get("userId");
        Object externalIdObj = body.get("externalPaymentId");
        if (userIdObj == null) return ResponseEntity.badRequest().body(Map.of("error", "userId required"));
        try {
            Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : Long.parseLong(userIdObj.toString());
            String externalId = externalIdObj != null ? externalIdObj.toString() : null;
            service.handleFailedPayment(userId, externalId);
            log.info("Pago fallido procesado: userId={}", userId);
            return ResponseEntity.ok(Map.of("status", "ok"));
        } catch (Exception e) {
            log.error("Error on-payment-failed: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/create-initial")
    public ResponseEntity<?> createInitial(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid X-Internal-Key"));
        Object userIdObj = body.get("userId");
        if (userIdObj == null) return ResponseEntity.badRequest().body(Map.of("error", "userId required"));
        try {
            Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : Long.parseLong(userIdObj.toString());
            Subscription sub = service.createInitialSubscription(userId);
            log.info("Suscripción inicial creada: userId={}", userId);
            return ResponseEntity.ok(Map.of("status", "ok", "subscriptionId", sub.getId()));
        } catch (Exception e) {
            log.error("Error create-initial: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    private boolean isValidKey(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
