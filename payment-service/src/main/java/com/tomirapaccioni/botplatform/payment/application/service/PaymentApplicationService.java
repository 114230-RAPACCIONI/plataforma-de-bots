package com.tomirapaccioni.botplatform.payment.application.service;

import com.tomirapaccioni.botplatform.payment.application.dto.CreatePreferenceResult;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
import com.tomirapaccioni.botplatform.payment.infrastructure.identity.IdentityClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoWebhookValidator;
import com.tomirapaccioni.botplatform.payment.infrastructure.subscription.SubscriptionClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentApplicationService {

    private final MercadoPagoClient mercadoPagoClient;
    private final MercadoPagoWebhookValidator webhookValidator;
    private final IdentityClient identityClient;
    private final SubscriptionClient subscriptionClient;

    public CreatePreferenceResult createPreference(Long userId, SubscriptionPlan plan, String backUrl, String bearerToken) {
        if (plan == SubscriptionPlan.FREE) {
            throw new IllegalArgumentException("El plan FREE no requiere pago");
        }
        var me = identityClient.getMe(bearerToken);
        if (me == null || me.getEmail() == null || me.getEmail().isBlank()) {
            throw new IllegalArgumentException("No se pudo obtener el email del usuario");
        }
        String effectiveBackUrl = (backUrl == null || backUrl.isBlank()) ? null : backUrl;
        String initPoint = mercadoPagoClient.createPreapproval(userId, plan, me.getEmail(), effectiveBackUrl);
        return CreatePreferenceResult.builder()
                .preferenceUrl(initPoint)
                .plan(plan.name())
                .amount(plan.getPrice().toString())
                .currency("ARS")
                .build();
    }

    public Map<String, String> processWebhook(Map<String, Object> payload, String xSignature, String xRequestId) {
        String dataId = extractDataId(payload);
        if (!webhookValidator.validate(xSignature, xRequestId, dataId)) {
            log.warn("Webhook rechazado: firma inválida");
            return Map.of("status", "error", "message", "Invalid webhook signature");
        }
        String type = (String) payload.get("type");
        String id = dataId != null ? dataId : extractIdFromData(payload);
        log.info("Webhook: type={}, id={}", type, id);

        if ("subscription_preapproval".equals(type) && id != null) {
            processSubscriptionNotification(id);
        } else if ("payment".equals(type) && id != null) {
            TransactionDTO tx = mercadoPagoClient.getPaymentStatus(id);
            if (tx != null) {
                processPaymentNotification(tx);
            }
        }
        return Map.of("status", "ok", "message", "Webhook procesado");
    }

    public void processCallback(String preapprovalId, String paymentId) {
        if (preapprovalId != null) {
            processSubscriptionNotification(preapprovalId);
        } else if (paymentId != null) {
            TransactionDTO tx = mercadoPagoClient.getPaymentStatus(paymentId);
            if (tx != null) processPaymentNotification(tx);
        }
    }

    /**
     * Obtiene el estado de un pago. Si currentUserId no es null, valida que el pago pertenezca al usuario (vía metadata en MP).
     */
    public TransactionDTO getPaymentStatus(String paymentId, Long currentUserId) {
        TransactionDTO tx = mercadoPagoClient.getPaymentStatus(paymentId);
        if (tx == null) return null;
        if (currentUserId != null) {
            Map<String, Object> metadata = mercadoPagoClient.getPaymentMetadata(paymentId);
            if (metadata != null && metadata.containsKey("user_id")) {
                Object uid = metadata.get("user_id");
                Long metaUserId = uid instanceof Number ? ((Number) uid).longValue() : null;
                if (metaUserId == null || !metaUserId.equals(currentUserId)) {
                    log.warn("GET status: payment {} no pertenece al usuario {}", paymentId, currentUserId);
                    return null;
                }
            }
        }
        return tx;
    }

    public boolean isConfigured() {
        return mercadoPagoClient.isConfigured();
    }

    @SuppressWarnings("unchecked")
    private String extractDataId(Map<String, Object> payload) {
        Object dataObj = payload.get("data");
        if (!(dataObj instanceof Map)) return null;
        Object idObj = ((Map<String, Object>) dataObj).get("id");
        return idObj != null ? String.valueOf(idObj) : null;
    }

    @SuppressWarnings("unchecked")
    private String extractIdFromData(Map<String, Object> payload) {
        Object dataObj = payload.get("data");
        if (!(dataObj instanceof Map)) return null;
        Object id = ((Map<String, Object>) dataObj).get("id");
        return id != null ? String.valueOf(id) : null;
    }

    private void processSubscriptionNotification(String preapprovalId) {
        String externalRef = mercadoPagoClient.getPreapprovalExternalReference(preapprovalId);
        if (externalRef == null || !externalRef.startsWith("user_")) {
            log.warn("External reference inválida para preapproval {}", preapprovalId);
            return;
        }
        try {
            String[] parts = externalRef.split("_plan_");
            if (parts.length != 2) return;
            Long userId = Long.parseLong(parts[0].replace("user_", ""));
            SubscriptionPlan plan = SubscriptionPlan.valueOf(parts[1]);
            subscriptionClient.onPaymentApproved(userId, plan, preapprovalId);
        } catch (Exception e) {
            log.error("Error procesando suscripción {}: {}", preapprovalId, e.getMessage(), e);
        }
    }

    private void processPaymentNotification(TransactionDTO transaction) {
        Map<String, Object> metadata = mercadoPagoClient.getPaymentMetadata(transaction.getTransactionId());
        if (metadata == null || metadata.isEmpty()) {
            log.warn("Sin metadata para pago {}", transaction.getTransactionId());
            return;
        }
        String userIdStr = (String) metadata.get("user_id");
        String planStr = (String) metadata.get("plan");
        if (userIdStr == null || planStr == null) {
            log.warn("Metadata incompleto para pago {}", transaction.getTransactionId());
            return;
        }
        try {
            Long userId = Long.parseLong(userIdStr);
            SubscriptionPlan plan = SubscriptionPlan.valueOf(planStr);
            if ("COMPLETED".equals(transaction.getStatus())) {
                subscriptionClient.onPaymentApproved(userId, plan, transaction.getTransactionId());
            } else if ("FAILED".equals(transaction.getStatus()) || "REJECTED".equals(transaction.getStatus()) || "CANCELLED".equals(transaction.getStatus())) {
                subscriptionClient.onPaymentFailed(userId, transaction.getTransactionId());
            }
        } catch (Exception e) {
            log.error("Error procesando notificación de pago {}: {}", transaction.getTransactionId(), e.getMessage(), e);
        }
    }
}
