package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.subscription.application.dto.UsageSummary;
import com.tomirapaccioni.botplatform.subscription.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.domain.Usage;
import com.tomirapaccioni.botplatform.subscription.domain.UsageIdempotencyRecord;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.IdentityClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.NotificationClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.WebhookClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.UsageIdempotencyRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.UsageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionApplicationService {

    @Value("${app.events.rabbitmq.enabled:false}")
    private boolean eventsRabbitmqEnabled;

    private final SubscriptionRepository subscriptionRepository;
    private final UsageRepository usageRepository;
    private final UsageIdempotencyRepository usageIdempotencyRepository;
    private final InvoiceService invoiceService;
    private final BotCatalogClient botCatalogClient;
    private final IdentityClient identityClient;
    private final NotificationClient notificationClient;
    private final AuditClient auditClient;
    private final WebhookClient webhookClient;
    private final PlatformEventPublisher platformEventPublisher;

    @Transactional
    public Subscription createInitialSubscription(Long userId) {
        if (subscriptionRepository.findByUserId(userId).isPresent()) {
            return subscriptionRepository.findByUserId(userId).get();
        }
        LocalDateTime now = LocalDateTime.now();
        Subscription sub = Subscription.builder()
                .userId(userId)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .startDate(now)
                .endDate(now.plusDays(14))
                .nextBillingDate(now.plusDays(14))
                .build();
        return subscriptionRepository.save(sub);
    }

    public Optional<Subscription> getActiveSubscription(Long userId) {
        Optional<Subscription> opt = subscriptionRepository.findByUserId(userId);
        if (opt.isEmpty()) return Optional.empty();
        Subscription sub = opt.get();
        if (sub.isExpired()) return Optional.empty();
        return Optional.of(sub);
    }

    public List<Subscription> getUserSubscriptions(Long userId) {
        return subscriptionRepository.findAllByUserId(userId);
    }

    @Transactional
    public Subscription subscribeToPlan(Long userId, SubscriptionPlan plan) {
        Optional<Subscription> existingOpt = subscriptionRepository.findByUserId(userId);
        LocalDateTime now = LocalDateTime.now();
        if (existingOpt.isPresent()) {
            Subscription existing = existingOpt.get();
            existing.setPlan(plan);
            existing.setStatus(SubscriptionStatus.ACTIVE);
            existing.setStartDate(now);
            existing.setNextBillingDate(now.plusMonths(1));
            existing.setEndDate(null);
            return subscriptionRepository.save(existing);
        }
        Subscription sub = Subscription.builder()
                .userId(userId)
                .plan(plan)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(now)
                .nextBillingDate(now.plusMonths(1))
                .build();
        return subscriptionRepository.save(sub);
    }

    @Transactional
    public Subscription changePlan(Long userId, SubscriptionPlan newPlan) {
        Subscription sub = subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("El usuario no tiene una suscripción activa"));
        if (!sub.isActive()) throw new IllegalStateException("La suscripción no está activa");
        String planFrom = sub.getPlan().name();
        sub.setPlan(newPlan);
        Subscription saved = subscriptionRepository.save(sub);
        auditClient.record(userId, "change_plan", "subscription", null, planFrom + "->" + newPlan.name());
        if (!eventsRabbitmqEnabled) {
            webhookClient.dispatch(userId, "plan_upgraded", Map.of("plan", newPlan.name(), "previousPlan", planFrom));
        }
        platformEventPublisher.publish(EventType.SUBSCRIPTION_UPDATED, userId, Map.of(
                EventPayloadKeys.PLAN, newPlan.name(),
                EventPayloadKeys.STATUS, sub.getStatus().name(),
                EventPayloadKeys.PREVIOUS_PLAN, planFrom));
        return saved;
    }

    @Transactional
    public Subscription cancelSubscription(Long userId) {
        Subscription sub = subscriptionRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("El usuario no tiene una suscripción activa"));
        sub.setStatus(SubscriptionStatus.CANCELLED);
        Subscription saved = subscriptionRepository.save(sub);
        platformEventPublisher.publish(EventType.SUBSCRIPTION_UPDATED, userId, Map.of(
                EventPayloadKeys.PLAN, saved.getPlan().name(),
                EventPayloadKeys.STATUS, SubscriptionStatus.CANCELLED.name(),
                EventPayloadKeys.PREVIOUS_PLAN, saved.getPlan().name()));
        return saved;
    }

    public int getBotLimit(SubscriptionPlan plan) {
        return plan.getBotLimit();
    }

    /**
     * Cantidad de bots del usuario (consulta a bot-catalog-service). 0 si no está configurado o falla.
     */
    public int getBotCountForUser(Long userId) {
        if (userId == null) return 0;
        return botCatalogClient.getBotCountByUserId(userId);
    }

    public List<Map<String, Object>> getBotsByUserId(Long userId) {
        if (userId == null) return List.of();
        return botCatalogClient.getBotsByUserId(userId);
    }

    public int getMessageLimit(SubscriptionPlan plan) {
        return plan.getMessageLimit();
    }

    /**
     * Límites de rate (rpm/rpd) según el plan activo del usuario. Para el gateway.
     */
    public Map<String, Object> getRateLimitsForUser(Long userId) {
        SubscriptionPlan plan = SubscriptionPlan.FREE;
        if (userId != null) {
            Optional<Subscription> opt = getActiveSubscription(userId);
            if (opt.isPresent()) {
                plan = opt.get().getPlan();
            }
        }
        return Map.of(
                "rate_limit_rpm", plan.getRateLimitRpm(),
                "rate_limit_rpd", plan.getRateLimitRpd(),
                "plan", plan.name()
        );
    }

    public boolean canCreateBot(Long userId, int currentBotCount) {
        Optional<Subscription> opt = getActiveSubscription(userId);
        if (opt.isEmpty()) return false;
        int limit = getBotLimit(opt.get().getPlan());
        if (limit == -1) return true;
        return currentBotCount < limit;
    }

    public boolean canProcessMessage(Long userId) {
        Optional<Subscription> opt = getActiveSubscription(userId);
        if (opt.isEmpty()) return false;
        int limit = getMessageLimit(opt.get().getPlan());
        if (limit == -1) return true;
        return getCurrentMessageCount(userId) < limit;
    }

    public int getCurrentMessageCount(Long userId) {
        YearMonth current = YearMonth.now();
        Integer count = usageRepository.getMessageCountForPeriod(userId, current.getYear(), current.getMonthValue());
        return count != null ? count : 0;
    }

    public double getUsagePercentage(Long userId) {
        Optional<Subscription> opt = getActiveSubscription(userId);
        if (opt.isEmpty()) return 0.0;
        int limit = getMessageLimit(opt.get().getPlan());
        if (limit == -1) return -1.0;
        int current = getCurrentMessageCount(userId);
        return (current * 100.0) / limit;
    }

    /**
     * Resumen de uso del usuario: mensajes, bots, límites y desglose por bot/API key.
     */
    public UsageSummary getUsageSummary(Long userId) {
        int currentCount = getCurrentMessageCount(userId);
        double usagePercentage = getUsagePercentage(userId);
        int botCount = getBotCountForUser(userId);
        List<Map<String, Object>> byBot = new ArrayList<>();
        for (Map<String, Object> bot : getBotsByUserId(userId)) {
            Object id = bot.get("id");
            byBot.add(Map.of(
                    "botId", id != null ? id.toString() : "",
                    "messages", 0
            ));
        }
        Optional<Subscription> subOpt = getActiveSubscription(userId);
        if (subOpt.isPresent()) {
            Subscription sub = subOpt.get();
            return UsageSummary.builder()
                    .currentCount(currentCount)
                    .botCount(botCount)
                    .usagePercentage(usagePercentage)
                    .messageLimit(getMessageLimit(sub.getPlan()))
                    .botLimit(getBotLimit(sub.getPlan()))
                    .plan(sub.getPlan().name())
                    .byBot(byBot)
                    .byApiKey(List.of())
                    .build();
        }
        return UsageSummary.builder()
                .currentCount(currentCount)
                .botCount(botCount)
                .usagePercentage(usagePercentage)
                .messageLimit(0)
                .botLimit(0)
                .plan("NONE")
                .byBot(byBot)
                .byApiKey(List.of())
                .build();
    }

    /**
     * Registra un mensaje para el usuario. Si se proporciona idempotencyKey y ya fue procesado, no incrementa (idempotente).
     */
    @Transactional
    public Usage recordMessage(Long userId) {
        return recordMessage(userId, null);
    }

    @Transactional
    public Usage recordMessage(Long userId, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            if (usageIdempotencyRepository.existsByUserIdAndIdempotencyKey(userId, idempotencyKey)) {
                log.debug("Idempotencia: userId={} clave {} ya procesada, no se incrementa uso", userId, idempotencyKey);
                YearMonth current = YearMonth.now();
                return usageRepository.findByUserIdAndPeriodYearAndPeriodMonth(userId, current.getYear(), current.getMonthValue())
                        .orElseThrow(() -> new IllegalStateException("Usage no encontrado para userId=" + userId));
            }
            try {
                usageIdempotencyRepository.save(UsageIdempotencyRecord.builder()
                        .idempotencyKey(idempotencyKey)
                        .userId(userId)
                        .build());
            } catch (DataIntegrityViolationException e) {
                log.debug("Idempotencia: userId={} clave {} ya insertada por otro hilo", userId, idempotencyKey);
                YearMonth current = YearMonth.now();
                return usageRepository.findByUserIdAndPeriodYearAndPeriodMonth(userId, current.getYear(), current.getMonthValue())
                        .orElseThrow(() -> new IllegalStateException("Usage no encontrado para userId=" + userId));
            }
        }
        YearMonth current = YearMonth.now();
        Usage usage = usageRepository.findByUserIdAndPeriodYearAndPeriodMonth(userId, current.getYear(), current.getMonthValue())
                .orElseGet(() -> {
                    Usage u = Usage.builder()
                            .userId(userId)
                            .periodYear(current.getYear())
                            .periodMonth(current.getMonthValue())
                            .messageCount(0)
                            .build();
                    return usageRepository.save(u);
                });
        usage.incrementMessageCount();
        usage = usageRepository.save(usage);
        checkAndNotifyLimits(userId, usage.getMessageCount());
        Optional<Subscription> subOpt = getActiveSubscription(userId);
        if (subOpt.isPresent()) {
            int limit = getMessageLimit(subOpt.get().getPlan());
            if (limit != -1 && usage.getMessageCount() >= limit) {
                Map<String, Object> limitPayload = Map.of(
                        EventPayloadKeys.MESSAGE_COUNT, usage.getMessageCount(),
                        EventPayloadKeys.MESSAGE_LIMIT, limit);
                if (!eventsRabbitmqEnabled) {
                    webhookClient.dispatch(userId, "limit_reached", limitPayload);
                }
                platformEventPublisher.publish(EventType.LIMIT_REACHED, userId, limitPayload);
            }
        }
        return usage;
    }

    @Transactional
    public Subscription activateSubscriptionAfterPayment(Long userId, SubscriptionPlan plan, String externalPaymentId) {
        Optional<Subscription> existingOpt = subscriptionRepository.findByUserId(userId);
        LocalDateTime now = LocalDateTime.now();
        Subscription sub;
        if (existingOpt.isPresent()) {
            sub = existingOpt.get();
            if (externalPaymentId != null && externalPaymentId.equals(sub.getExternalSubscriptionId())
                    && sub.getPlan() == plan && sub.getStatus() == SubscriptionStatus.ACTIVE) {
                log.debug("Idempotencia: mismo pago ya aplicado userId={} externalId={}", userId, externalPaymentId);
                return sub;
            }
            sub.setPlan(plan);
            sub.setStatus(SubscriptionStatus.ACTIVE);
            sub.setStartDate(now);
            sub.setNextBillingDate(now.plusMonths(1));
            sub.setEndDate(null);
            sub.setExternalSubscriptionId(externalPaymentId);
        } else {
            sub = Subscription.builder()
                    .userId(userId)
                    .plan(plan)
                    .status(SubscriptionStatus.ACTIVE)
                    .startDate(now)
                    .nextBillingDate(now.plusMonths(1))
                    .externalSubscriptionId(externalPaymentId)
                    .build();
        }
        sub = subscriptionRepository.save(sub);
        auditClient.record(userId, "change_plan", "subscription", null, "payment:" + plan.name());
        invoiceService.ensureInvoiceForPayment(userId, plan);
        IdentityClient.UserInfo user = identityClient.getUserById(userId);
        if (user != null && user.email != null) {
            notificationClient.sendSubscriptionActivated(user.email, user.name, plan.name());
        }
        if (!eventsRabbitmqEnabled) {
            webhookClient.dispatch(userId, "plan_upgraded", Map.of("plan", plan.name(), "source", "payment"));
        }
        platformEventPublisher.publish(EventType.SUBSCRIPTION_UPDATED, userId, Map.of(
                EventPayloadKeys.PLAN, plan.name(),
                EventPayloadKeys.STATUS, SubscriptionStatus.ACTIVE.name()));
        return sub;
    }

    @Transactional
    public void handleFailedPayment(Long userId, String externalPaymentId) {
        subscriptionRepository.findByUserId(userId).ifPresent(sub -> {
            if (sub.isActive()) {
                sub.setStatus(SubscriptionStatus.PAST_DUE);
                subscriptionRepository.save(sub);
                IdentityClient.UserInfo user = identityClient.getUserById(userId);
                if (user != null && user.email != null) {
                    notificationClient.sendPaymentFailed(user.email, user.name, sub.getPlan().name());
                }
                if (!eventsRabbitmqEnabled) {
                    webhookClient.dispatch(userId, "payment_failed", Map.of("plan", sub.getPlan().name()));
                }
            }
        });
    }

    private void checkAndNotifyLimits(Long userId, int currentCount) {
        Optional<Subscription> opt = getActiveSubscription(userId);
        if (opt.isEmpty()) return;
        int limit = getMessageLimit(opt.get().getPlan());
        if (limit == -1) return;
        double usagePercentage = (currentCount * 100.0) / limit;
        boolean shouldNotify = (usagePercentage >= 80.0 && usagePercentage < 81.0) ||
                (usagePercentage >= 100.0 && usagePercentage < 101.0);
        if (shouldNotify) {
            IdentityClient.UserInfo user = identityClient.getUserById(userId);
            if (user != null && user.email != null) {
                notificationClient.sendMessageLimit(user.email, user.name, currentCount, limit, usagePercentage);
            }
        }
    }
}
