package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;

/**
 * Acciones de escritura del panel super admin sobre suscripciones.
 */
public interface AdminCommandService {

    Subscription changePlanByAdmin(Long adminUserId, Long subscriptionId, SubscriptionPlan newPlan);

    /**
     * Dispara manualmente la activación de suscripción (p. ej. cuando falló el callback de Mercado Pago).
     */
    Subscription triggerActivationByAdmin(Long adminUserId, Long userId, SubscriptionPlan plan, String externalPaymentId);
}
