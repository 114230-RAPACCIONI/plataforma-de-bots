package com.tomirapaccioni.botplatform.subscription.application.service.impl;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.application.service.AdminCommandService;
import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminCommandServiceImpl implements AdminCommandService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionApplicationService subscriptionApplicationService;
    private final AuditClient auditClient;

    @Override
    @Transactional
    public Subscription changePlanByAdmin(Long adminUserId, Long subscriptionId, SubscriptionPlan newPlan) {
        Subscription sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Suscripción no encontrada"));
        String previous = sub.getPlan() != null ? sub.getPlan().name() : null;
        sub.setPlan(newPlan);
        Subscription saved = subscriptionRepository.save(sub);
        auditClient.record(adminUserId, "admin_subscription_updated", "subscription", String.valueOf(subscriptionId), "plan=" + (previous != null ? previous + "->" : "") + newPlan.name());
        return saved;
    }

    @Override
    @Transactional
    public Subscription triggerActivationByAdmin(Long adminUserId, Long userId, SubscriptionPlan plan, String externalPaymentId) {
        Subscription sub = subscriptionApplicationService.activateSubscriptionAfterPayment(userId, plan, externalPaymentId);
        auditClient.record(adminUserId, "admin_triggered_subscription_activation", "subscription", String.valueOf(sub.getId()), "userId=" + userId + " plan=" + plan.name());
        return sub;
    }
}
