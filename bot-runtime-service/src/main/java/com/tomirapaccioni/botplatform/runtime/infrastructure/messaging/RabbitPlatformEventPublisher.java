package com.tomirapaccioni.botplatform.runtime.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.Map;
import java.util.UUID;

/**
 * Publica eventos al exchange RabbitMQ platform.messages (para message.*). Routing key = eventType.
 * Se registra como bean desde {@link com.tomirapaccioni.botplatform.runtime.config.PlatformEventPublisherConfig} cuando existe RabbitTemplate.
 */
@Slf4j
@RequiredArgsConstructor
public class RabbitPlatformEventPublisher implements PlatformEventPublisher {

    public static final String EXCHANGE_MESSAGES = "platform.messages";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void publish(EventType eventType, Long userId, Map<String, Object> payload) {
        if (eventType == null) return;
        try {
            PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .source("bot-runtime-service")
                    .userId(userId)
                    .payload(payload != null ? payload : Map.of())
                    .build();
            String json = objectMapper.writeValueAsString(envelope);
            rabbitTemplate.convertAndSend(EXCHANGE_MESSAGES, eventType.getType(), json);
            log.debug("Evento publicado: {} userId={}", eventType.getType(), userId);
        } catch (JsonProcessingException e) {
            log.warn("Error serializando evento {}: {}", eventType.getType(), e.getMessage());
        } catch (Exception e) {
            log.warn("Error publicando evento {}: {}", eventType.getType(), e.getMessage());
        }
    }
}
