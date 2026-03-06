package com.tomirapaccioni.botplatform.admin.controller;

import com.tomirapaccioni.botplatform.admin.client.PaymentAdminClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin Payments", description = "Estado del servicio de pagos (solo super admin)")
public class AdminPaymentsController {

    private final PaymentAdminClient paymentAdminClient;

    @GetMapping("/payments/status")
    @Operation(summary = "Estado del servicio de pagos (Mercado Pago configurado)")
    public ResponseEntity<?> getPaymentServiceStatus() {
        try {
            ResponseEntity<Map<String, Object>> resp = paymentAdminClient.getStatus();
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "payment-service unreachable: " + e.getMessage()));
        }
    }
}
