package com.tomirapaccioni.botplatform.payment.application.service;

import com.tomirapaccioni.botplatform.payment.application.dto.MercadoPagoWebhookPayload;
import com.tomirapaccioni.botplatform.payment.application.dto.CreatePreferenceResult;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.payment.infrastructure.identity.IdentityClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoWebhookValidator;
import com.tomirapaccioni.botplatform.payment.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.PaymentMetadataUtils;
import com.tomirapaccioni.botplatform.payment.infrastructure.subscription.SubscriptionClient;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.EventType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
    private final PlatformEventPublisher platformEventPublisher;

    @Value("${app.events.rabbitmq.enabled:false}")
    private boolean eventsRabbitmqEnabled;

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
        var parsed = MercadoPagoWebhookPayload.fromMap(payload);
        if (parsed.isEmpty()) {
            log.warn("Webhook rechazado: payload inválido (falta type o data.id)");
            return Map.of("status", "error", "message", "Invalid webhook payload");
        }
        MercadoPagoWebhookPayload wp = parsed.get();
        String dataId = wp.getData().getId();
        if (!webhookValidator.validate(xSignature, xRequestId, dataId)) {
            log.warn("Webhook rechazado: firma inválida");
            return Map.of("status", "error", "message", "Invalid webhook signature");
        }
        String type = wp.getType();
        String id = dataId;
        log.info("Webhook: type={}, id={}", type, id);

        if ("subscription_preapproval".equals(type)) {
            processSubscriptionNotification(id);
        } else if ("payment".equals(type)) {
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
                Long metaUserId = PaymentMetadataUtils.extractUserId(metadata);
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
            if (!eventsRabbitmqEnabled) {
                subscriptionClient.onPaymentApproved(userId, plan, preapprovalId);
            }
            platformEventPublisher.publish(EventType.PAYMENT_APPROVED, userId, Map.of(
                    EventPayloadKeys.PLAN, plan.name(),
                    EventPayloadKeys.EXTERNAL_PAYMENT_ID, preapprovalId));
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
        Long userId = PaymentMetadataUtils.extractUserId(metadata);
        SubscriptionPlan plan = PaymentMetadataUtils.extractPlan(metadata);
        if (userId == null || plan == null) {
            log.warn("Metadata incompleto para pago {}", transaction.getTransactionId());
            return;
        }
        if ("COMPLETED".equals(transaction.getStatus())) {
            if (!eventsRabbitmqEnabled) {
                subscriptionClient.onPaymentApproved(userId, plan, transaction.getTransactionId());
            }
            platformEventPublisher.publish(EventType.PAYMENT_APPROVED, userId, Map.of(
                    EventPayloadKeys.PLAN, plan.name(),
                    EventPayloadKeys.EXTERNAL_PAYMENT_ID, transaction.getTransactionId()));
        } else if ("FAILED".equals(transaction.getStatus()) || "REJECTED".equals(transaction.getStatus()) || "CANCELLED".equals(transaction.getStatus())) {
            if (!eventsRabbitmqEnabled) {
                subscriptionClient.onPaymentFailed(userId, transaction.getTransactionId());
            }
            platformEventPublisher.publish(EventType.PAYMENT_FAILED, userId, Map.of(
                    EventPayloadKeys.EXTERNAL_PAYMENT_ID, transaction.getTransactionId()));
        }
    }
}
