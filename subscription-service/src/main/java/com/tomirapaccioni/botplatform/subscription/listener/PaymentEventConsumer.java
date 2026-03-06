package com.tomirapaccioni.botplatform.subscription.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.config.RabbitMQEventsConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consume payment.approved y payment.failed del bus y actualiza la suscripción.
 * La llamada HTTP desde payment-service se mantiene como respaldo.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class PaymentEventConsumer {

    private final SubscriptionApplicationService subscriptionApplicationService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_SUBSCRIPTION_PAYMENTS)
    public void handlePaymentEvent(String messageBody) {
        try {
            PlatformEventEnvelope envelope = objectMapper.readValue(messageBody, PlatformEventEnvelope.class);
            Long userId = envelope.userId();
            if (userId == null) {
                log.debug("Evento de pago sin userId, ignorado: {}", envelope.eventType());
                return;
            }
            Map<String, Object> payload = envelope.payload() != null ? envelope.payload() : Map.of();
            String eventType = envelope.eventType();

            if ("payment.approved".equals(eventType)) {
                SubscriptionPlan plan = extractPlan(payload);
                String externalPaymentId = extractString(payload, EventPayloadKeys.EXTERNAL_PAYMENT_ID);
                if (plan != null && externalPaymentId != null) {
                    subscriptionApplicationService.activateSubscriptionAfterPayment(userId, plan, externalPaymentId);
                    log.debug("Suscripción activada por evento: userId={} plan={}", userId, plan);
                } else {
                    log.warn("payment.approved sin plan o externalPaymentId: payload={}", payload);
                }
            } else if ("payment.failed".equals(eventType)) {
                String externalPaymentId = extractString(payload, EventPayloadKeys.EXTERNAL_PAYMENT_ID);
                subscriptionApplicationService.handleFailedPayment(userId, externalPaymentId != null ? externalPaymentId : "");
                log.debug("Pago fallido procesado por evento: userId={}", userId);
            }
        } catch (Exception e) {
            log.warn("Error procesando evento de pago: {}", e.getMessage());
        }
    }

    private SubscriptionPlan extractPlan(Map<String, Object> payload) {
        String planStr = extractString(payload, EventPayloadKeys.PLAN);
        if (planStr == null || planStr.isBlank()) return null;
        try {
            return SubscriptionPlan.valueOf(planStr);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String extractString(Map<String, Object> payload, String key) {
        Object v = payload.get(key);
        return v != null ? v.toString() : null;
    }
}
