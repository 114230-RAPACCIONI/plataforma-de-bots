package com.tomirapaccioni.botplatform.subscription.controller;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminChangePlanRequestDTO;
import com.tomirapaccioni.botplatform.subscription.application.dto.admin.AdminTriggerActivationRequestDTO;
import com.tomirapaccioni.botplatform.subscription.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.subscription.application.service.AdminQueryService;
import com.tomirapaccioni.botplatform.subscription.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/internal/admin")
@RequiredArgsConstructor
public class InternalAdminController {

    private final AdminQueryService adminQueryService;
    private final AdminCommandService adminCommandService;
    private final InternalKeyValidator internalKeyValidator;

    @GetMapping("/subscriptions")
    public ResponseEntity<?> listSubscriptions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) SubscriptionStatus status,
            @RequestParam(required = false) SubscriptionPlan plan,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));
        Page<?> result = adminQueryService.listSubscriptions(pageable, userId, status, plan);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/subscriptions/{subscriptionId}")
    public ResponseEntity<?> getSubscriptionDetail(
            @PathVariable Long subscriptionId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return adminQueryService.getSubscriptionDetail(subscriptionId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/subscriptions/trigger-activation")
    public ResponseEntity<?> triggerActivationByAdmin(
            @Valid @RequestBody AdminTriggerActivationRequestDTO body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Long adminUserId = parseAdminUserId(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required for audit"));
        }
        try {
            adminCommandService.triggerActivationByAdmin(adminUserId, body.getUserId(), body.getPlan(), body.getExternalPaymentId());
            return ResponseEntity.ok(Map.of("status", "ok", "userId", body.getUserId(), "plan", body.getPlan().name()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
        }
    }

    @PatchMapping("/subscriptions/{subscriptionId}/plan")
    public ResponseEntity<?> changePlanByAdmin(
            @PathVariable Long subscriptionId,
            @Valid @RequestBody AdminChangePlanRequestDTO body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        Long adminUserId = parseAdminUserId(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required for audit"));
        }
        try {
            adminCommandService.changePlanByAdmin(adminUserId, subscriptionId, body.getPlan());
            return ResponseEntity.ok(Map.of("status", "ok", "subscriptionId", subscriptionId, "plan", body.getPlan().name()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    private static Long parseAdminUserId(String header) {
        if (header == null || header.isBlank()) return null;
        try {
            return Long.parseLong(header.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
