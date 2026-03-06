package com.tomirapaccioni.botplatform.botcatalog.application.service;

/**
 * Servicio que resuelve "qué puede hacer este usuario en este recurso".
 * Lógica en capa de aplicación; los controllers delegan aquí antes de operaciones sensibles.
 */
public interface PermissionService {

    /**
     * Indica si el usuario puede editar (actualizar, eliminar, publicar) el bot.
     * Requiere: ser dueño (bot personal) o tener rol MEMBER+ en la organización del bot.
     */
    boolean canEditBot(Long userId, String botId);

    /**
     * Indica si el usuario puede ver el bot.
     * Requiere: ser dueño o tener rol VIEWER+ en la organización del bot.
     */
    boolean canViewBot(Long userId, String botId);
}
