package com.tomirapaccioni.botplatform.audit.domain;

/**
 * Acciones auditables según PROMPT_IMPLEMENTACIONES (Fase 4).
 */
public enum AuditAction {
    create_bot,
    update_bot,
    delete_bot,
    create_api_key,
    delete_api_key,
    change_plan,
    login
}
