package com.tomirapaccioni.botplatform.contracts;

import java.math.BigDecimal;

/**
 * Planes de suscripción — fuente única de verdad para toda la plataforma.
 * subscription-service es el owner del dominio; payment-service y bot-runtime
 * referencian este enum para consistencia en APIs y límites.
 */
public enum SubscriptionPlan {
    FREE,
    STARTER,
    PROFESSIONAL,
    ENTERPRISE;

    public BigDecimal getPrice() {
        return switch (this) {
            case FREE -> BigDecimal.ZERO;
            case STARTER -> new BigDecimal("29.00");
            case PROFESSIONAL -> new BigDecimal("99.00");
            case ENTERPRISE -> new BigDecimal("299.00");
        };
    }

    public int getBotLimit() {
        return switch (this) {
            case FREE -> 1;
            case STARTER -> 3;
            case PROFESSIONAL -> 10;
            case ENTERPRISE -> -1;
        };
    }

    public int getMessageLimit() {
        return switch (this) {
            case FREE -> 100;
            case STARTER -> 1000;
            case PROFESSIONAL -> 10000;
            case ENTERPRISE -> -1;
        };
    }

    /** Límite de requests por minuto para rate limiting en gateway. -1 = sin límite. */
    public int getRateLimitRpm() {
        return switch (this) {
            case FREE -> 60;
            case STARTER -> 120;
            case PROFESSIONAL -> 300;
            case ENTERPRISE -> 1000;
        };
    }

    /** Límite de requests por día para rate limiting en gateway. -1 = sin límite. */
    public int getRateLimitRpd() {
        return switch (this) {
            case FREE -> 2_000;
            case STARTER -> 10_000;
            case PROFESSIONAL -> 50_000;
            case ENTERPRISE -> -1;
        };
    }
}
