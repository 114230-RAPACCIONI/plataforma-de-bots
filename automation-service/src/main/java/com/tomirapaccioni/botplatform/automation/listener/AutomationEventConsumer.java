package com.tomirapaccioni.botplatform.automation.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.automation.application.service.AutomationExecutionService;
import com.tomirapaccioni.botplatform.automation.config.RabbitMQEventsConfig;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumidor de eventos de la plataforma para el motor de automatización.
 * Escucha message.received, message.responded, conversation.created y ejecuta las reglas que coincidan.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class AutomationEventConsumer {

    private final AutomationExecutionService executionService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_AUTOMATION)
    public void handlePlatformEvent(byte[] message) {
        try {
            PlatformEventEnvelope envelope = objectMapper.readValue(message, PlatformEventEnvelope.class);
            if (envelope.eventId() == null || envelope.eventType() == null) {
                log.warn("Event without eventId or eventType, skipping");
                return;
            }
            Long userId = envelope.userId();
            if (userId == null) {
                log.debug("Event without userId, skipping automation");
                return;
            }
            Map<String, Object> payload = envelope.payload() != null ? envelope.payload() : Map.of();
            executionService.processEvent(
                envelope.eventId(),
                envelope.eventType(),
                userId,
                payload
            );
        } catch (Exception e) {
            log.error("Error processing automation event: {}", e.getMessage());
        }
    }
}
