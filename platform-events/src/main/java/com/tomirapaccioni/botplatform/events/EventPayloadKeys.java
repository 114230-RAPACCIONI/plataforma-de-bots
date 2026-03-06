package com.tomirapaccioni.botplatform.events;

/**
 * Nombres estándar de claves en el payload de eventos, para que productores y consumidores usen los mismos nombres.
 * Ver docs/EVENT_BUS_RABBITMQ.md para el contenido esperado por evento.
 */
public final class EventPayloadKeys {

    private EventPayloadKeys() {}

    // Mensajes y conversación
    public static final String BOT_ID = "botId";
    public static final String SESSION_ID = "sessionId";
    public static final String MESSAGE_ID = "messageId";
    public static final String CONVERSATION_CONTEXT_ID = "conversationContextId";
    public static final String CHANNEL = "channel";
    public static final String EXTERNAL_CONTACT_ID = "externalContactId";
    public static final String INTENT = "intent";
    public static final String SUCCESS = "success";
    /** Latencia de respuesta en milisegundos (message.responded). */
    public static final String LATENCY_MS = "latencyMs";
    public static final String CONTENT = "content";

    // Suscripción
    public static final String USER_ID = "userId";
    public static final String PLAN = "plan";
    public static final String STATUS = "status";
    public static final String PREVIOUS_PLAN = "previousPlan";
    public static final String MESSAGE_COUNT = "messageCount";
    public static final String MESSAGE_LIMIT = "messageLimit";

    // Pago
    public static final String EXTERNAL_PAYMENT_ID = "externalPaymentId";

    // Bot
    public static final String VERSION_ID = "versionId";

    // Organización
    public static final String ORGANIZATION_ID = "organizationId";
}
