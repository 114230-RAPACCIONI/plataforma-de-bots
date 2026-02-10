package com.tomirapaccioni.botplatform.payment.domain;

import java.math.BigDecimal;

/**
 * Planes de suscripción (misma definición que en el monolito/subscription-service).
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
}
