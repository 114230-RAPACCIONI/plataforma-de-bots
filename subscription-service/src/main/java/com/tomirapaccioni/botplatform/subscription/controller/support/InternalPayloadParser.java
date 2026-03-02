package com.tomirapaccioni.botplatform.subscription.controller.support;

import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;

import java.util.Map;

/**
 * Parsea el body de los endpoints internos (on-payment-approved, on-payment-failed, create-initial).
 * Métodos pequeños y testeables de forma aislada.
 */
public final class InternalPayloadParser {

    private InternalPayloadParser() {}

    /**
     * Parsea userId desde un objeto (Number o String).
     */
    public static Long parseUserId(Object userIdObj) {
        if (userIdObj == null) return null;
        if (userIdObj instanceof Number) return ((Number) userIdObj).longValue();
        try {
            return Long.parseLong(userIdObj.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parsea plan desde el body.
     */
    public static SubscriptionPlan parsePlan(Object planObj) {
        if (planObj == null) return null;
        try {
            return SubscriptionPlan.valueOf(planObj.toString().trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Parsea externalId como string (puede ser null).
     */
    public static String parseExternalId(Object externalIdObj) {
        return externalIdObj != null ? externalIdObj.toString() : null;
    }

    /**
     * Resultado para on-payment-approved: userId, plan, externalPaymentId.
     */
    public static class PaymentApprovedPayload {
        private final Long userId;
        private final SubscriptionPlan plan;
        private final String externalPaymentId;

        public PaymentApprovedPayload(Long userId, SubscriptionPlan plan, String externalPaymentId) {
            this.userId = userId;
            this.plan = plan;
            this.externalPaymentId = externalPaymentId;
        }

        public Long getUserId() { return userId; }
        public SubscriptionPlan getPlan() { return plan; }
        public String getExternalPaymentId() { return externalPaymentId; }
    }

    /**
     * Parsea body de on-payment-approved. Devuelve null si faltan userId o plan.
     */
    public static PaymentApprovedPayload parsePaymentApproved(Map<String, Object> body) {
        if (body == null) return null;
        Object userIdObj = body.get("userId");
        Object planObj = body.get("plan");
        if (userIdObj == null || planObj == null) return null;
        Long userId = parseUserId(userIdObj);
        SubscriptionPlan plan = parsePlan(planObj);
        if (userId == null || plan == null) return null;
        String externalId = parseExternalId(body.get("externalPaymentId"));
        return new PaymentApprovedPayload(userId, plan, externalId);
    }

    /**
     * Resultado para on-payment-failed y create-initial: userId y opcionalmente externalId.
     */
    public static class UserIdPayload {
        private final Long userId;
        private final String externalPaymentId;

        public UserIdPayload(Long userId, String externalPaymentId) {
            this.userId = userId;
            this.externalPaymentId = externalPaymentId;
        }

        public Long getUserId() { return userId; }
        public String getExternalPaymentId() { return externalPaymentId; }
    }

    /**
     * Parsea body de on-payment-failed (userId requerido, externalPaymentId opcional).
     */
    public static UserIdPayload parsePaymentFailed(Map<String, Object> body) {
        if (body == null) return null;
        Object userIdObj = body.get("userId");
        if (userIdObj == null) return null;
        Long userId = parseUserId(userIdObj);
        if (userId == null) return null;
        String externalId = parseExternalId(body.get("externalPaymentId"));
        return new UserIdPayload(userId, externalId);
    }

    /**
     * Parsea body de create-initial (solo userId requerido).
     */
    public static Long parseCreateInitial(Map<String, Object> body) {
        if (body == null) return null;
        return parseUserId(body.get("userId"));
    }
}
