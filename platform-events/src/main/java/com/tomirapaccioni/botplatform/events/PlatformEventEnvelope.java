package com.tomirapaccioni.botplatform.events;

import java.time.Instant;
import java.util.Map;

/**
 * Envelope común para todos los eventos de la plataforma.
 * Se serializa a JSON para RabbitMQ (u otro bus). El payload es un mapa flexible por tipo de evento.
 *
 * @see EventType
 * @see docs/ EVENT_BUS_RABBITMQ.md
 */
public record PlatformEventEnvelope(
        String eventId,
        String eventType,
        Instant timestamp,
        String source,
        String version,
        Long userId,
        Long organizationId,
        String correlationId,
        Map<String, Object> payload
) {
    public static final String SCHEMA_VERSION = "1.0";

    /**
     * Crea un builder para el envelope. eventId y timestamp pueden generarse en el builder si no se pasan.
     */
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String eventId;
        private String eventType;
        private Instant timestamp;
        private String source;
        private String version = SCHEMA_VERSION;
        private Long userId;
        private Long organizationId;
        private String correlationId;
        private Map<String, Object> payload;

        public Builder eventId(String eventId) {
            this.eventId = eventId;
            return this;
        }

        public Builder eventType(String eventType) {
            this.eventType = eventType;
            return this;
        }

        public Builder eventType(EventType type) {
            this.eventType = type != null ? type.getType() : null;
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder source(String source) {
            this.source = source;
            return this;
        }

        public Builder version(String version) {
            this.version = version;
            return this;
        }

        public Builder userId(Long userId) {
            this.userId = userId;
            return this;
        }

        public Builder organizationId(Long organizationId) {
            this.organizationId = organizationId;
            return this;
        }

        public Builder correlationId(String correlationId) {
            this.correlationId = correlationId;
            return this;
        }

        public Builder payload(Map<String, Object> payload) {
            this.payload = payload;
            return this;
        }

        public PlatformEventEnvelope build() {
            return new PlatformEventEnvelope(
                    eventId,
                    eventType,
                    timestamp != null ? timestamp : Instant.now(),
                    source,
                    version,
                    userId,
                    organizationId,
                    correlationId,
                    payload != null ? payload : Map.of()
            );
        }
    }
}
