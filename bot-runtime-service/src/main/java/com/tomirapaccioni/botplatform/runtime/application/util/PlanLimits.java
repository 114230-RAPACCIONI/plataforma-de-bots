package com.tomirapaccioni.botplatform.runtime.application.util;

import com.tomirapaccioni.botplatform.runtime.domain.subscription.SubscriptionPlan;

/**
 * Límites por plan (mensajes/mes). Misma lógica que subscription-service.
 */
public final class PlanLimits {

    private PlanLimits() {}

    public static int getMessageLimit(SubscriptionPlan plan) {
        if (plan == null) return 100;
        return switch (plan) {
            case FREE -> 100;
            case STARTER -> 1000;
            case PROFESSIONAL -> 10000;
            case ENTERPRISE -> -1;
        };
    }
}
