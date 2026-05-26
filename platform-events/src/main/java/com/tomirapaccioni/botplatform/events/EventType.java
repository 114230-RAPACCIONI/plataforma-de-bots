package com.tomirapaccioni.botplatform.events;

/**
 * Tipos de evento de la plataforma. El valor devuelto por {@link #getType()} es el que se envía en el envelope (eventType).
 * Ver docs/EVENT_BUS_RABBITMQ.md y GUIA_IMPLEMENTACION_CHECKLIST Fase 1.
 */
public enum EventType {

    MESSAGE_RECEIVED("message.received"),
    MESSAGE_RESPONDED("message.responded"),
    CONVERSATION_CREATED("conversation.created"),
    CONVERSATION_CLOSED("conversation.closed"),

    SUBSCRIPTION_UPDATED("subscription.updated"),
    SUBSCRIPTION_EXPIRED("subscription.expired"),
    LIMIT_REACHED("limit.reached"),

    PAYMENT_APPROVED("payment.approved"),
    PAYMENT_FAILED("payment.failed"),

    USER_REGISTERED("user.registered"),
    USER_DELETED("user.deleted"),
    BOT_PUBLISHED("bot.published"),

    CONTACT_CREATED("contact.created"),
    CONTACT_LINKED("contact.linked");

    private final String type;

    EventType(String type) {
        this.type = type;
    }

    public String getType() {
        return type;
    }
}
