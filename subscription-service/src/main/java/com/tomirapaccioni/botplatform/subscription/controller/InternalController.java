package com.tomirapaccioni.botplatform.subscription.controller;

import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.subscription.controller.support.InternalPayloadParser;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    private final InternalKeyValidator internalKeyValidator;

    @PostMapping("/on-payment-approved")
    public ResponseEntity<?> onPaymentApproved(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        InternalPayloadParser.PaymentApprovedPayload payload = InternalPayloadParser.parsePaymentApproved(body);
        if (payload == null) return ResponseEntity.badRequest().body(Map.of("error", "userId and plan required"));
        try {
            Subscription sub = service.activateSubscriptionAfterPayment(payload.getUserId(), payload.getPlan(), payload.getExternalPaymentId());
            log.info("Suscripción activada: userId={}, plan={}", payload.getUserId(), payload.getPlan());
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
        if (!internalKeyValidator.isValid(key)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        InternalPayloadParser.UserIdPayload payload = InternalPayloadParser.parsePaymentFailed(body);
        if (payload == null) return ResponseEntity.badRequest().body(Map.of("error", "userId required"));
        try {
            service.handleFailedPayment(payload.getUserId(), payload.getExternalPaymentId());
            log.info("Pago fallido procesado: userId={}", payload.getUserId());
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
        if (!internalKeyValidator.isValid(key)) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        Long userId = InternalPayloadParser.parseCreateInitial(body);
        if (userId == null) return ResponseEntity.badRequest().body(Map.of("error", "userId required"));
        try {
            Subscription sub = service.createInitialSubscription(userId);
            log.info("Suscripción inicial creada: userId={}", userId);
            return ResponseEntity.ok(Map.of("status", "ok", "subscriptionId", sub.getId()));
        } catch (Exception e) {
            log.error("Error create-initial: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/subscription/rate-limits")
    public ResponseEntity<?> getRateLimits(
            @RequestParam Long userId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return ResponseEntity.ok(service.getRateLimitsForUser(userId));
    }

}
