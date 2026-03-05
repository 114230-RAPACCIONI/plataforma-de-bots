package com.tomirapaccioni.botplatform.automation.application.port;

import java.util.Map;

/**
 * Ejecutor de una acción de automatización. Recibe la config de la acción (type, config) y el payload del evento.
 */
public interface ActionExecutor {

    /** Tipo de acción (ej. send_webhook, send_email). */
    String getActionType();

    /**
     * Ejecuta la acción. config viene del JSON de la regla; eventPayload es el payload del evento que disparó la regla.
     * @return true si la acción se ejecutó correctamente
     */
    boolean execute(Map<String, Object> config, Map<String, Object> eventPayload);
}
