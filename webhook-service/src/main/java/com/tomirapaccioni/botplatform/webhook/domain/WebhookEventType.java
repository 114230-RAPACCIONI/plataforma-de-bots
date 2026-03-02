package com.tomirapaccioni.botplatform.webhook.domain;

/**
 * Eventos que pueden disparar un webhook.
 */
public enum WebhookEventType {
    message_processed,
    conversation_closed,
    limit_reached,
    bot_published,
    bot_version_rollback,
    plan_upgraded,
    payment_failed
}
