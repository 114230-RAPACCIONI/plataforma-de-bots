package com.tomirapaccioni.botplatform.identity.infrastructure.messaging;

import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.identity.application.port.PlatformEventPublisher;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

@Slf4j
public class NoOpPlatformEventPublisher implements PlatformEventPublisher {

    @Override
    public void publish(EventType eventType, Long userId, Map<String, Object> payload) {
        log.trace("Eventos deshabilitados: {} userId={}", eventType != null ? eventType.getType() : null, userId);
    }
}
