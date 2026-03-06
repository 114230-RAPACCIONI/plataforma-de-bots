package com.tomirapaccioni.botplatform.subscription.controller.support;

import java.util.Map;

/**
 * Resuelve userId e idempotency key desde parámetros, body y contexto de seguridad.
 * Permite testear la lógica de resolución de forma aislada.
 */
public final class RecordMessageRequestResolver {

    private RecordMessageRequestResolver() {}

    /**
     * Resultado de la resolución: userId puede ser null (no autorizado).
     */
    public static class Resolved {
        private final Long userId;
        private final String idempotencyKey;

        public Resolved(Long userId, String idempotencyKey) {
            this.userId = userId;
            this.idempotencyKey = idempotencyKey;
        }

        public Long getUserId() { return userId; }
        public String getIdempotencyKey() { return idempotencyKey; }
    }

    /**
     * Resuelve userId: primero param, luego body.userId, luego securityUserId.
     */
    public static Long resolveUserId(Long paramUserId, Map<String, Object> body, Long securityUserId) {
        if (paramUserId != null) return paramUserId;
        if (body != null && body.get("userId") != null) {
            Object u = body.get("userId");
            if (u instanceof Number) return ((Number) u).longValue();
            try {
                return Long.parseLong(u.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return securityUserId;
    }

    /**
     * Resuelve idempotency key: header tiene prioridad, luego body.idempotencyKey.
     */
    public static String resolveIdempotencyKey(String headerKey, Map<String, Object> body) {
        if (headerKey != null && !headerKey.isBlank()) return headerKey;
        if (body != null && body.containsKey("idempotencyKey")) {
            Object k = body.get("idempotencyKey");
            return k != null ? k.toString() : null;
        }
        return null;
    }

    /**
     * Resuelve todo en un solo paso.
     */
    public static Resolved resolve(Long paramUserId, Map<String, Object> body, String idempotencyHeader, Long securityUserId) {
        Long userId = resolveUserId(paramUserId, body, securityUserId);
        String key = resolveIdempotencyKey(idempotencyHeader, body);
        return new Resolved(userId, key);
    }
}
