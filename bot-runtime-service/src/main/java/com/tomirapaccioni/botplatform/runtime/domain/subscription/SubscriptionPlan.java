package com.tomirapaccioni.botplatform.runtime.domain.subscription;

import java.math.BigDecimal;

public enum SubscriptionPlan {
    FREE, STARTER, PROFESSIONAL, ENTERPRISE;

    public BigDecimal getPrice() {
        return switch (this) {
            case FREE -> BigDecimal.ZERO;
            case STARTER -> new BigDecimal("29.00");
            case PROFESSIONAL -> new BigDecimal("99.00");
            case ENTERPRISE -> new BigDecimal("299.00");
        };
    }
}
