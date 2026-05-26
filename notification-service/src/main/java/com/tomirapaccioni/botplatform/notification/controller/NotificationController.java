package com.tomirapaccioni.botplatform.notification.controller;

import com.tomirapaccioni.botplatform.notification.application.dto.*;
import com.tomirapaccioni.botplatform.notification.application.service.NotificationApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notificaciones", description = "Envío de emails (verificación, bienvenida, suscripción, límites)")
public class NotificationController {

    private final NotificationApplicationService notificationApplicationService;

    @PostMapping("/verification")
    @Operation(summary = "Email de verificación")
    public ResponseEntity<Map<String, Object>> sendVerification(@Valid @RequestBody VerificationRequest request) {
        boolean ok = notificationApplicationService.sendVerification(request);
        return ResponseEntity.ok(Map.of("sent", ok, "type", "verification"));
    }

    @PostMapping("/password-reset")
    @Operation(summary = "Email para restablecer contraseña")
    public ResponseEntity<Map<String, Object>> sendPasswordReset(@Valid @RequestBody PasswordResetRequest request) {
        boolean ok = notificationApplicationService.sendPasswordReset(request);
        return ResponseEntity.ok(Map.of("sent", ok, "type", "password-reset"));
    }

    @PostMapping("/welcome")
    @Operation(summary = "Email de bienvenida")
    public ResponseEntity<Map<String, Object>> sendWelcome(@Valid @RequestBody WelcomeRequest request) {
        boolean ok = notificationApplicationService.sendWelcome(request);
        return ResponseEntity.ok(Map.of("sent", ok, "type", "welcome"));
    }

    @PostMapping("/subscription-activated")
    @Operation(summary = "Email de suscripción activada")
    public ResponseEntity<Map<String, Object>> sendSubscriptionActivated(@Valid @RequestBody SubscriptionActivatedRequest request) {
        boolean ok = notificationApplicationService.sendSubscriptionActivated(request);
        return ResponseEntity.ok(Map.of("sent", ok, "type", "subscription-activated"));
    }

    @PostMapping("/payment-failed")
    @Operation(summary = "Email de pago fallido")
    public ResponseEntity<Map<String, Object>> sendPaymentFailed(@Valid @RequestBody PaymentFailedRequest request) {
        boolean ok = notificationApplicationService.sendPaymentFailed(request);
        return ResponseEntity.ok(Map.of("sent", ok, "type", "payment-failed"));
    }

    @PostMapping("/message-limit")
    @Operation(summary = "Email de límite de mensajes (advertencia o alcanzado)")
    public ResponseEntity<Map<String, Object>> sendMessageLimit(@Valid @RequestBody MessageLimitRequest request) {
        boolean ok = notificationApplicationService.sendMessageLimit(request);
        return ResponseEntity.ok(Map.of("sent", ok, "type", "message-limit"));
    }
}
