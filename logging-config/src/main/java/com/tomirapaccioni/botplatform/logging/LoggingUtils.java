package com.tomirapaccioni.botplatform.logging;

/**
 * Utilidades para logging seguro: enmascarar datos sensibles.
 * Usar en mensajes de log para cumplir buenas prácticas de seguridad.
 */
public final class LoggingUtils {

    private static final String MASK = "***";

    /**
     * Enmascara un email mostrando solo los 2 primeros caracteres y el dominio.
     * Ej: "user@domain.com" → "us***@domain.com"
     */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return MASK;
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return MASK;
        }
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() <= 2) {
            return local + MASK + domain;
        }
        return local.substring(0, 2) + MASK + domain;
    }

    /**
     * Enmascara un token o API key mostrando solo los 4 últimos caracteres (si hay).
     */
    public static String maskToken(String token) {
        if (token == null || token.isBlank()) {
            return MASK;
        }
        if (token.length() <= 4) {
            return MASK;
        }
        return MASK + token.substring(token.length() - 4);
    }

    private LoggingUtils() {}
}
