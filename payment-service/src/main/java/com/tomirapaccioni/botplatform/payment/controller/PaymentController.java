package com.tomirapaccioni.botplatform.payment.controller;

import com.tomirapaccioni.botplatform.payment.application.dto.CreatePreferenceResult;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.payment.application.service.PaymentApplicationService;
import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
import com.tomirapaccioni.botplatform.payment.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Pagos", description = "Crear preferencias, webhook y estado de pago")
public class PaymentController {

    private final PaymentApplicationService paymentService;

    @PostMapping("/create-preference")
    @Operation(summary = "Crear suscripción de pago (Mercado Pago)")
    public ResponseEntity<?> createPreference(
            @RequestParam SubscriptionPlan plan,
            @RequestParam(required = false, defaultValue = "") String backUrl,
            @RequestHeader(value = "Authorization", required = false) String authorization) {

        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        if (!paymentService.isConfigured()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "payment_not_configured", "message", "Mercado Pago no configurado"));
        }
        try {
            CreatePreferenceResult result = paymentService.createPreference(userId, plan, backUrl, authorization);
            return ResponseEntity.ok(Map.of(
                    "preference_url", result.getPreferenceUrl(),
                    "plan", result.getPlan(),
                    "amount", result.getAmount(),
                    "currency", result.getCurrency()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/webhook")
    @Operation(summary = "Webhook Mercado Pago")
    public ResponseEntity<Map<String, String>> webhook(
            @RequestBody Map<String, Object> data,
            @RequestHeader(value = "x-signature", required = false) String xSignature,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {
        Map<String, String> result = paymentService.processWebhook(data, xSignature, xRequestId);
        if ("error".equals(result.get("status"))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(result);
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/callback")
    @Operation(summary = "Callback tras checkout")
    public ResponseEntity<Map<String, String>> callback(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String payment_id,
            @RequestParam(required = false) String preapproval_id) {
        log.info("Callback: status={}, payment_id={}, preapproval_id={}", status, payment_id, preapproval_id);
        paymentService.processCallback(preapproval_id, payment_id);
        return ResponseEntity.ok(Map.of("status", "ok", "message", "Procesado correctamente"));
    }

    @GetMapping("/status/{paymentId}")
    @Operation(summary = "Estado de un pago")
    public ResponseEntity<TransactionDTO> getStatus(@PathVariable String paymentId) {
        Long userId = SecurityUtils.getCurrentUserId();
        TransactionDTO tx = paymentService.getPaymentStatus(paymentId, userId);
        if (tx == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(tx);
    }
}
