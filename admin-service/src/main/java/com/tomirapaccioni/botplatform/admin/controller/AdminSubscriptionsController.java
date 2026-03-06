package com.tomirapaccioni.botplatform.admin.controller;

import com.tomirapaccioni.botplatform.admin.client.SubscriptionAdminClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin Subscriptions", description = "Listado y detalle de suscripciones (solo super admin)")
public class AdminSubscriptionsController {

    private final SubscriptionAdminClient subscriptionAdminClient;

    @GetMapping("/subscriptions")
    @Operation(summary = "Listar suscripciones (paginado)")
    public ResponseEntity<?> listSubscriptions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String plan) {
        try {
            ResponseEntity<Map<String, Object>> resp = subscriptionAdminClient.listSubscriptions(page, size, userId, status, plan);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "subscription-service unreachable: " + e.getMessage()));
        }
    }

    @GetMapping("/subscriptions/{subscriptionId}")
    @Operation(summary = "Detalle de suscripción")
    public ResponseEntity<?> getSubscriptionDetail(@PathVariable Long subscriptionId) {
        try {
            ResponseEntity<Map<String, Object>> resp = subscriptionAdminClient.getSubscriptionDetail(subscriptionId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "subscription-service unreachable: " + e.getMessage()));
        }
    }

    @PostMapping("/subscriptions/trigger-activation")
    @Operation(summary = "Disparar activación de suscripción manualmente (p. ej. callback MP falló)")
    public ResponseEntity<?> triggerActivation(
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        Long adminUserId = parseLong(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required"));
        }
        Object userIdObj = body != null ? body.get("userId") : null;
        Object planObj = body != null ? body.get("plan") : null;
        if (userIdObj == null || planObj == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "userId and plan required"));
        }
        Long userId = toLong(userIdObj);
        if (userId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "userId must be a number"));
        }
        String plan = planObj.toString().trim();
        String externalPaymentId = body != null && body.containsKey("externalPaymentId") ? String.valueOf(body.get("externalPaymentId")) : null;
        if (externalPaymentId != null && "null".equals(externalPaymentId)) externalPaymentId = null;
        try {
            ResponseEntity<Map<String, Object>> resp = subscriptionAdminClient.triggerActivationByAdmin(userId, plan, externalPaymentId, adminUserId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "subscription-service unreachable: " + e.getMessage()));
        }
    }

    @PatchMapping("/subscriptions/{subscriptionId}/plan")
    @Operation(summary = "Cambiar plan de la suscripción (admin)")
    public ResponseEntity<?> changePlan(
            @PathVariable Long subscriptionId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        Long adminUserId = parseLong(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required"));
        }
        String plan = body != null ? body.get("plan") : null;
        if (plan == null || plan.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "body.plan required"));
        }
        try {
            ResponseEntity<Map<String, Object>> resp = subscriptionAdminClient.changePlanByAdmin(subscriptionId, plan, adminUserId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "subscription-service unreachable: " + e.getMessage()));
        }
    }

    private static Long parseLong(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long toLong(Object obj) {
        if (obj == null) return null;
        if (obj instanceof Number) return ((Number) obj).longValue();
        try {
            return Long.parseLong(obj.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
