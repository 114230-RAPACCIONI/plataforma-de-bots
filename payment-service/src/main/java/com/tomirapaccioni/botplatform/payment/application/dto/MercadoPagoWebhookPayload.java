package com.tomirapaccioni.botplatform.payment.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Value;

/**
 * DTO tipado para el payload del webhook de Mercado Pago.
 * Valida estructura mínima: type y data.id.
 */
@Value
@Builder
public class MercadoPagoWebhookPayload {

    @NotBlank(message = "type es requerido")
    String type;

    @NotNull(message = "data es requerido")
    Data data;

    @Value
    @Builder
    public static class Data {
        @NotBlank(message = "data.id es requerido")
        String id;
    }

    /**
     * Parsea un Map (payload raw) a este DTO. Retorna empty si falta type o data.id.
     */
    public static java.util.Optional<MercadoPagoWebhookPayload> fromMap(java.util.Map<String, Object> payload) {
        if (payload == null) return java.util.Optional.empty();
        Object typeObj = payload.get("type");
        Object dataObj = payload.get("data");
        if (typeObj == null || typeObj.toString().isBlank()) return java.util.Optional.empty();
        if (!(dataObj instanceof java.util.Map)) return java.util.Optional.empty();
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> dataMap = (java.util.Map<String, Object>) dataObj;
        Object idObj = dataMap.get("id");
        if (idObj == null || idObj.toString().isBlank()) return java.util.Optional.empty();
        return java.util.Optional.of(MercadoPagoWebhookPayload.builder()
                .type(typeObj.toString())
                .data(MercadoPagoWebhookPayload.Data.builder().id(idObj.toString()).build())
                .build());
    }
}
