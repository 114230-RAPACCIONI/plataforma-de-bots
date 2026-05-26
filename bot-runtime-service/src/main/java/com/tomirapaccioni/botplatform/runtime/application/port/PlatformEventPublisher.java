package com.tomirapaccioni.botplatform.runtime.application.port;

import com.tomirapaccioni.botplatform.events.EventType;

import java.util.Map;

/**
 * Publica eventos de plataforma al bus (RabbitMQ). Cuando el bus no está configurado, se usa una implementación no-op.
 */
public interface PlatformEventPublisher {

    /**
     * Publica un evento al exchange correspondiente al tipo. No lanza excepciones; fallos se registran en log.
     *
     * @param eventType tipo de evento (determina exchange y routing key)
     * @param userId    usuario de plataforma (opcional)
     * @param payload   datos del evento (mapa serializable a JSON)
     */
    void publish(EventType eventType, Long userId, Map<String, Object> payload);
}
