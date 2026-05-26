package com.tomirapaccioni.botplatform.subscription.controller;

import com.tomirapaccioni.botplatform.subscription.application.dto.PlanCatalogItem;
import com.tomirapaccioni.botplatform.subscription.application.dto.UsageSummary;
import com.tomirapaccioni.botplatform.subscription.application.service.InvoiceService;
import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.controller.support.RecordMessageRequestResolver;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.Usage;
import com.tomirapaccioni.botplatform.subscription.infrastructure.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
    @Operation(summary = "Listar planes disponibles (solo identificadores)")
    public ResponseEntity<SubscriptionPlan[]> getPlans() {
        return ResponseEntity.ok(SubscriptionPlan.values());
    }

    @GetMapping("/plans/catalog")
    @Operation(summary = "Catálogo público de planes con precio, moneda, límites y features")
    public ResponseEntity<List<PlanCatalogItem>> getPlansCatalog() {
        List<PlanCatalogItem> catalog = java.util.Arrays.stream(SubscriptionPlan.values())
                .map(PlanCatalogItem::from)
                .toList();
        return ResponseEntity.ok(catalog);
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
            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) Map<String, Object> body) {
        RecordMessageRequestResolver.Resolved resolved = RecordMessageRequestResolver.resolve(
                userId, body, idempotencyKey, SecurityUtils.getCurrentUserId());
        if (resolved.getUserId() == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Usage usage = service.recordMessage(resolved.getUserId(), resolved.getIdempotencyKey());
        return ResponseEntity.ok(Map.of(
                "messageCount", usage.getMessageCount(),
                "periodYear", usage.getPeriodYear(),
                "periodMonth", usage.getPeriodMonth()
        ));
    }

    @GetMapping("/usage")
    @Operation(summary = "Uso detallado: mensajes, bots, límites, porcentaje y desglose por bot/API key")
    public ResponseEntity<UsageSummary> getUsage(@RequestParam(required = false) Long userId) {
        Long resolved = resolveUserId(userId);
        if (resolved == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(service.getUsageSummary(resolved));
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

    @GetMapping(value = "/invoices/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Descargar factura en PDF")
    public ResponseEntity<byte[]> getInvoicePdf(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return invoiceService.getPdfBytes(id, userId)
                .map(pdf -> {
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentDispositionFormData("attachment", "factura-" + id + ".pdf");
                    return ResponseEntity.ok().headers(headers).body(pdf);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    private Long resolveUserId(Long paramUserId) {
        if (paramUserId != null) return paramUserId;
        return SecurityUtils.getCurrentUserId();
    }
}
