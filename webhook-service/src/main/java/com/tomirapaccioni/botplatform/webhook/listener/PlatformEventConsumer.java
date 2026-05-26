package com.tomirapaccioni.botplatform.webhook.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import com.tomirapaccioni.botplatform.webhook.config.RabbitMQEventsConfig;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.service.WebhookDeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consume eventos del bus (platform.messages, platform.subscriptions) y crea entregas webhook
 * reutilizando {@link WebhookDeliveryService#dispatchEvent}. El endpoint POST /dispatch se mantiene como fallback.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class PlatformEventConsumer {

    private final WebhookDeliveryService deliveryService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_WEBHOOK_MESSAGES)
    public void handleMessage(String messageBody) {
        handleEnvelope(messageBody);
    }

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_WEBHOOK_SUBSCRIPTIONS)
    public void handleSubscription(String messageBody) {
        handleEnvelope(messageBody);
    }

    private void handleEnvelope(String messageBody) {
        try {
            PlatformEventEnvelope envelope = objectMapper.readValue(messageBody, PlatformEventEnvelope.class);
            Long userId = envelope.userId();
            if (userId == null) {
                log.debug("Evento sin userId, ignorado: {}", envelope.eventType());
                return;
            }
            WebhookEventType webhookEventType = mapToWebhookEventType(envelope.eventType());
            if (webhookEventType == null) {
                log.trace("Evento no mapeado a webhook: {}", envelope.eventType());
                return;
            }
            Map<String, Object> payload = envelope.payload() != null ? new java.util.HashMap<>(envelope.payload()) : new java.util.HashMap<>();
            if (envelope.eventId() != null && !envelope.eventId().isBlank()) {
                payload.put("_eventId", envelope.eventId());
            }
            deliveryService.dispatchEvent(userId, webhookEventType, payload);
            log.debug("Webhook dispatch desde evento: {} userId={}", envelope.eventType(), userId);
        } catch (Exception e) {
            log.warn("Error procesando evento del bus: {}", e.getMessage());
        }
    }

    /**
     * Mapea eventType de plataforma (message.responded, etc.) a WebhookEventType para entregas.
     */
    private WebhookEventType mapToWebhookEventType(String eventType) {
        if (eventType == null) return null;
        return switch (eventType) {
            case "message.responded" -> WebhookEventType.message_processed;
            case "subscription.updated" -> WebhookEventType.plan_upgraded;
            case "limit.reached" -> WebhookEventType.limit_reached;
            case "bot.published" -> WebhookEventType.bot_published;
            default -> null;
        };
    }
}
