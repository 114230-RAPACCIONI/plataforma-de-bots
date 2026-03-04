package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;

/**
 * Genera claves de idempotencia para evitar doble conteo de mensajes.
 */
public final class IdempotencyKeyGenerator {

    private IdempotencyKeyGenerator() {}

    /**
     * Genera clave de idempotencia: requestId del cliente si existe,
     * o sessionId + hash(mensaje) para deduplicar reintentos.
     */
    public static String generate(BotRequestDTO request, String sessionId) {
        if (request.getRequestId() != null && !request.getRequestId().isBlank()) {
            return request.getRequestId();
        }
        if (request.getSessionId() != null && request.getMessage() != null) {
            return request.getSessionId() + "-" + Integer.toHexString(
                    (request.getSessionId() + "|" + request.getMessage()).hashCode());
        }
        return null;
    }
}
