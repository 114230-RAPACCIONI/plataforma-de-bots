package com.tomirapaccioni.botplatform.subscription.domain;

import java.math.BigDecimal;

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
}
