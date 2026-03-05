package com.tomirapaccioni.botplatform.crm.infrastructure.messaging;

import com.tomirapaccioni.botplatform.crm.application.port.ContactLinkedEventPublisher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Implementación del puerto ContactLinkedEventPublisher: publica en platform.messages cuando RabbitMQ está habilitado.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "true")
public class CrmPlatformEventPublisher implements ContactLinkedEventPublisher {

    private static final String EXCHANGE_MESSAGES = "platform.messages";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void publishContactLinked(Long userId, Long contactId, String conversationId) {
        publish(EventType.CONTACT_LINKED, userId, Map.of(
                "contactId", contactId,
                "conversationId", conversationId != null ? conversationId : ""
        ));
    }

    public void publishContactCreated(Long userId, Long contactId) {
        publish(EventType.CONTACT_CREATED, userId, Map.of("contactId", contactId));
    }

    private void publish(EventType eventType, Long userId, Map<String, Object> payload) {
        if (eventType == null) return;
        try {
            PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .source("crm-service")
                    .userId(userId)
                    .payload(payload != null ? payload : Map.of())
                    .build();
            String json = objectMapper.writeValueAsString(envelope);
            rabbitTemplate.convertAndSend(EXCHANGE_MESSAGES, eventType.getType(), json);
            log.debug("Evento publicado: {} userId={} contactId={}", eventType.getType(), userId, payload.get("contactId"));
        } catch (JsonProcessingException e) {
            log.warn("Error serializando evento {}: {}", eventType.getType(), e.getMessage());
        } catch (Exception e) {
            log.warn("Error publicando evento {}: {}", eventType.getType(), e.getMessage());
        }
    }
}
