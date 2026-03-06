package com.tomirapaccioni.botplatform.audit.domain;

/**
 * Acciones auditables. Incluye acciones desde eventos del bus (user_registered, subscription_updated, payment_approved, message_responded).
 * Ver docs/EVENT_BUS_RABBITMQ.md y docs/PLATFORM_ANALYSIS_AND_DEVELOPER_DOCUMENTATION.md.
 */
public enum AuditAction {
    create_bot,
    update_bot,
    delete_bot,
    create_api_key,
    delete_api_key,
    change_plan,
    login,
    /** Desde evento user.registered (identity-service). */
    user_registered,
    /** Desde evento subscription.updated (subscription-service). */
    subscription_updated,
    /** Desde evento payment.approved (payment-service). */
    payment_approved,
    /** Desde evento payment.failed (payment-service). */
    payment_failed,
    /** Desde evento message.responded (bot-runtime-service). */
    message_responded,
    /** Panel super admin: cambio de estado de usuario (ACTIVE, SUSPENDED, etc.). */
    admin_user_status_changed,
    /** Panel super admin: email verificado manualmente. */
    admin_email_verified,
    /** Panel super admin: contraseña reseteada por admin. */
    admin_password_reset,
    /** Panel super admin: organización editada. */
    admin_organization_updated,
    /** Panel super admin: suscripción/plan modificado. */
    admin_subscription_updated,
    /** Panel super admin: bot activado/desactivado. */
    admin_bot_active_changed,
    /** Panel super admin: activación de suscripción disparada manualmente (p. ej. callback MP falló). */
    admin_triggered_subscription_activation
}
