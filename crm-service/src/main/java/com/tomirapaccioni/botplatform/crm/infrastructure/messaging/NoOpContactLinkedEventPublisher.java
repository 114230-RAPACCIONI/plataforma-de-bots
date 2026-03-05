package com.tomirapaccioni.botplatform.crm.infrastructure.messaging;

import com.tomirapaccioni.botplatform.crm.application.port.ContactLinkedEventPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Implementación no-op del puerto cuando RabbitMQ no está habilitado (no se publican eventos).
 * Se registra cuando app.events.rabbitmq.enabled != true para que siempre exista un bean del puerto.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.events.rabbitmq.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpContactLinkedEventPublisher implements ContactLinkedEventPublisher {

    @Override
    public void publishContactLinked(Long userId, Long contactId, String conversationId) {
        log.trace("Eventos deshabilitados: contact.linked userId={} contactId={}", userId, contactId);
    }
}
