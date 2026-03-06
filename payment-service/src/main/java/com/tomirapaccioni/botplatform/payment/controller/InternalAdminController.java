package com.tomirapaccioni.botplatform.payment.controller;

import com.tomirapaccioni.botplatform.payment.application.service.PaymentApplicationService;
import com.tomirapaccioni.botplatform.payment.config.InternalKeyValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoints internos para el panel super admin (estado del servicio de pagos).
 */
@RestController
@RequestMapping("/api/internal/admin")
@RequiredArgsConstructor
public class InternalAdminController {

    private final PaymentApplicationService paymentApplicationService;
    private final InternalKeyValidator internalKeyValidator;

    @GetMapping("/status")
    public ResponseEntity<?> status(
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return ResponseEntity.ok(Map.of("configured", paymentApplicationService.isConfigured()));
    }
}
