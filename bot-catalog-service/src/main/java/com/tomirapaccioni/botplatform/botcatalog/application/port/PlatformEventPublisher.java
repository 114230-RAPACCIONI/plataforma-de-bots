package com.tomirapaccioni.botplatform.botcatalog.application.port;

import com.tomirapaccioni.botplatform.events.EventType;

import java.util.Map;

/**
 * Publica eventos de plataforma al bus (RabbitMQ). Cuando el bus no está configurado, se usa implementación no-op.
 */
public interface PlatformEventPublisher {

    void publish(EventType eventType, Long userId, Map<String, Object> payload);
}
