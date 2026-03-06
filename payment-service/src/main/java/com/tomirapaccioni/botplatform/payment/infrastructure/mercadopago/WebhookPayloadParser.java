package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import java.util.Map;

/**
 * Extrae datos del payload de webhook de Mercado Pago.
 * Responsabilidad única: parsing del payload.
 */
public final class WebhookPayloadParser {

    private WebhookPayloadParser() {}

    @SuppressWarnings("unchecked")
    public static String extractDataId(Map<String, Object> payload) {
        Object dataObj = payload.get("data");
        if (!(dataObj instanceof Map)) return null;
        Object idObj = ((Map<String, Object>) dataObj).get("id");
        return idObj != null ? String.valueOf(idObj) : null;
    }

    public static String extractType(Map<String, Object> payload) {
        Object type = payload.get("type");
        return type != null ? String.valueOf(type) : null;
    }
}
