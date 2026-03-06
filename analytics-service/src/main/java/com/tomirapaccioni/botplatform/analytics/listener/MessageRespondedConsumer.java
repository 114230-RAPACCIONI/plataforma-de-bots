package com.tomirapaccioni.botplatform.analytics.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.analytics.application.service.UsageAggregateService;
import com.tomirapaccioni.botplatform.analytics.config.RabbitMQEventsConfig;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;

/**
 * Consumidor de message.responded para persistir agregados de uso (mensajes por usuario/bot/día).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class MessageRespondedConsumer {

    private final UsageAggregateService usageAggregateService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_ANALYTICS)
    public void handleMessageResponded(byte[] message) {
        try {
            PlatformEventEnvelope envelope = objectMapper.readValue(message, PlatformEventEnvelope.class);
            if (!"message.responded".equals(envelope.eventType())) return;
            Long userId = envelope.userId();
            if (userId == null) return;
            Map<String, Object> payload = envelope.payload() != null ? envelope.payload() : Map.of();
            Object botIdObj = payload.get(EventPayloadKeys.BOT_ID);
            String botId = botIdObj != null ? botIdObj.toString() : null;
            Object latencyObj = payload.get(EventPayloadKeys.LATENCY_MS);
            Long latencyMs = latencyObj instanceof Number ? ((Number) latencyObj).longValue() : null;
            Object intentObj = payload.get(EventPayloadKeys.INTENT);
            String intent = intentObj != null ? intentObj.toString() : null;
            usageAggregateService.recordMessage(userId, botId, LocalDate.now(), latencyMs, intent);
        } catch (Exception e) {
            log.warn("Error processing message.responded for analytics: {}", e.getMessage());
        }
    }
}
