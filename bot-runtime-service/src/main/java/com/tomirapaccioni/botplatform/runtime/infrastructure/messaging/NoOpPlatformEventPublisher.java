package com.tomirapaccioni.botplatform.runtime.infrastructure.messaging;

import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * Implementación no-op cuando RabbitMQ no está configurado. No hace nada.
 * Se registra como bean desde {@link com.tomirapaccioni.botplatform.runtime.config.PlatformEventPublisherConfig}.
 */
@Slf4j
public class NoOpPlatformEventPublisher implements PlatformEventPublisher {

    @Override
    public void publish(EventType eventType, Long userId, Map<String, Object> payload) {
        log.trace("Eventos deshabilitados: {} (userId={})", eventType != null ? eventType.getType() : null, userId);
    }
}
