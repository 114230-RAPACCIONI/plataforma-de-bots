package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;

import java.util.Map;

/**
 * Utilidades para extraer datos de metadata de pagos de Mercado Pago.
 * Centraliza el parsing de tipos inconsistentes (Number vs String).
 */
public final class PaymentMetadataUtils {

    private PaymentMetadataUtils() {}

    /**
     * Extrae userId de metadata. MP puede devolver user_id como Number o String.
     */
    public static Long extractUserId(Map<String, Object> metadata) {
        if (metadata == null || !metadata.containsKey("user_id")) return null;
        Object uid = metadata.get("user_id");
        if (uid instanceof Number) return ((Number) uid).longValue();
        if (uid instanceof String) {
            try {
                return Long.parseLong((String) uid);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * Extrae plan de metadata. MP devuelve plan como String.
     */
    public static SubscriptionPlan extractPlan(Map<String, Object> metadata) {
        if (metadata == null || !metadata.containsKey("plan")) return null;
        Object planObj = metadata.get("plan");
        if (planObj == null) return null;
        try {
            return SubscriptionPlan.valueOf(String.valueOf(planObj));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
