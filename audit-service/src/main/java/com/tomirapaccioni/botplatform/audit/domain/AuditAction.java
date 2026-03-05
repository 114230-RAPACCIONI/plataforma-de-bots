package com.tomirapaccioni.botplatform.audit.domain;

/**
 * Acciones auditables según PROMPT_IMPLEMENTACIONES (Fase 4).
 * Incluye acciones desde eventos del bus (user_registered, subscription_updated, payment_approved, message_responded).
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
    message_responded
}
