package com.tomirapaccioni.botplatform.notification.domain;

/**
 * Tipos de notificación soportados. Determina plantilla y flujo.
 */
public enum NotificationType {
    VERIFY_EMAIL,
    RESET_PASSWORD,
    WELCOME,
    SUBSCRIPTION_ACTIVATED,
    PAYMENT_FAILED,
    MESSAGE_LIMIT,
    ACCOUNT_LOCKED
}
