package com.tomirapaccioni.botplatform.subscription.controller;

import com.tomirapaccioni.botplatform.subscription.application.service.InvoiceService;
import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.Usage;
import com.tomirapaccioni.botplatform.subscription.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/subscriptions")
@RequiredArgsConstructor
@Tag(name = "Suscripciones", description = "Planes, suscripción actual, uso")
public class SubscriptionController {

    private final SubscriptionApplicationService service;
    private final InvoiceService invoiceService;

    @GetMapping("/plans")
    @Operation(summary = "Listar planes disponibles")
    public ResponseEntity<SubscriptionPlan[]> getPlans() {
        return ResponseEntity.ok(SubscriptionPlan.values());
    }

    @GetMapping("/current")
    @Operation(summary = "Suscripción actual del usuario (JWT)")
    public ResponseEntity<Subscription> getCurrent() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return service.getActiveSubscription(userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/subscribe")
    @Operation(summary = "Suscribirse a un plan")
    public ResponseEntity<?> subscribe(@RequestBody Map<String, String> body) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        SubscriptionPlan plan = body != null && body.containsKey("plan") ? SubscriptionPlan.valueOf(body.get("plan")) : null;
        if (plan == null) return ResponseEntity.badRequest().body(Map.of("error", "plan required"));
        try {
            return ResponseEntity.ok(service.subscribeToPlan(userId, plan));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/upgrade")
    @Operation(summary = "Cambiar de plan")
    public ResponseEntity<?> upgrade(@RequestBody Map<String, String> body) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        SubscriptionPlan plan = body != null && body.containsKey("plan") ? SubscriptionPlan.valueOf(body.get("plan")) : null;
        if (plan == null) return ResponseEntity.badRequest().body(Map.of("error", "plan required"));
        try {
            return ResponseEntity.ok(service.changePlan(userId, plan));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/cancel")
    @Operation(summary = "Cancelar suscripción")
    public ResponseEntity<?> cancel() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            return ResponseEntity.ok(service.cancelSubscription(userId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/active")
    @Operation(summary = "Suscripción activa (JWT o X-Internal-Key + X-User-Id)")
    public ResponseEntity<Subscription> getActive(@RequestParam(required = false) Long userId) {
        Long resolved = resolveUserId(userId);
        if (resolved == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return service.getActiveSubscription(resolved)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/can-create-bot")
    public ResponseEntity<Map<String, Boolean>> canCreateBot(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "0") int currentCount) {
        Long resolved = resolveUserId(userId);
        if (resolved == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(Map.of("allowed", service.canCreateBot(resolved, currentCount)));
    }

    @GetMapping("/can-process-message")
    public ResponseEntity<Map<String, Boolean>> canProcessMessage(@RequestParam(required = false) Long userId) {
        Long resolved = resolveUserId(userId);
        if (resolved == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(Map.of("allowed", service.canProcessMessage(resolved)));
    }

    @PostMapping("/record-message")
    public ResponseEntity<?> recordMessage(
            @RequestParam(required = false) Long userId,
            @RequestBody(required = false) Map<String, Long> body) {
        Long resolved = userId != null ? userId : (body != null && body.containsKey("userId") ? body.get("userId") : null);
        if (resolved == null) resolved = SecurityUtils.getCurrentUserId();
        if (resolved == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Usage usage = service.recordMessage(resolved);
        return ResponseEntity.ok(Map.of(
                "messageCount", usage.getMessageCount(),
                "periodYear", usage.getPeriodYear(),
                "periodMonth", usage.getPeriodMonth()
        ));
    }

    @GetMapping("/usage")
    @Operation(summary = "Uso detallado: mensajes, bots, límites y porcentaje")
    public ResponseEntity<Map<String, Object>> getUsage(@RequestParam(required = false) Long userId) {
        Long resolved = resolveUserId(userId);
        if (resolved == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        int currentCount = service.getCurrentMessageCount(resolved);
        double usagePercentage = service.getUsagePercentage(resolved);
        int botCount = service.getBotCountForUser(resolved);
        return service.getActiveSubscription(resolved)
                .map(sub -> ResponseEntity.<Map<String, Object>>ok(Map.of(
                        "currentCount", currentCount,
                        "messageLimit", service.getMessageLimit(sub.getPlan()),
                        "botCount", botCount,
                        "botLimit", service.getBotLimit(sub.getPlan()),
                        "usagePercentage", usagePercentage,
                        "plan", sub.getPlan().name()
                )))
                .orElse(ResponseEntity.ok(Map.of(
                        "currentCount", currentCount,
                        "messageLimit", 0,
                        "botCount", botCount,
                        "botLimit", 0,
                        "usagePercentage", 0.0,
                        "plan", "NONE"
                )));
    }

    @GetMapping("/invoices")
    @Operation(summary = "Listar facturas del usuario")
    public ResponseEntity<List<Invoice>> getInvoices() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<Invoice> invoices = invoiceService.findByUserId(userId);
        return ResponseEntity.ok(invoices);
    }

    @GetMapping("/invoices/{id}")
    @Operation(summary = "Obtener factura por ID")
    public ResponseEntity<Invoice> getInvoiceById(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return invoiceService.findByIdAndUserId(id, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private Long resolveUserId(Long paramUserId) {
        if (paramUserId != null) return paramUserId;
        return SecurityUtils.getCurrentUserId();
    }
}
