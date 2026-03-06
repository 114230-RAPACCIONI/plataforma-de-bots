package com.tomirapaccioni.botplatform.audit.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.audit.config.RabbitMQEventsConfig;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class AuditEventConsumer {

    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_AUDIT_SUBSCRIPTIONS)
    public void handleSubscriptionEvent(byte[] message) {
        processMessage(message);
    }

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_AUDIT_PAYMENTS)
    public void handlePaymentEvent(byte[] message) {
        processMessage(message);
    }

    @RabbitListener(queues = RabbitMQEventsConfig.QUEUE_AUDIT_MESSAGES)
    public void handleMessageEvent(byte[] message) {
        processMessage(message);
    }

    private void processMessage(byte[] message) {
        try {
            PlatformEventEnvelope envelope = objectMapper.readValue(message, PlatformEventEnvelope.class);
            if (envelope.userId() == null) {
                log.debug("Audit event skipped: missing userId");
                return;
            }
            auditService.recordFromPlatformEvent(
                    envelope.eventType(),
                    envelope.userId(),
                    envelope.eventId(),
                    envelope.payload()
            );
        } catch (Exception e) {
            log.warn("Error processing audit event: {}", e.getMessage());
        }
    }
}
