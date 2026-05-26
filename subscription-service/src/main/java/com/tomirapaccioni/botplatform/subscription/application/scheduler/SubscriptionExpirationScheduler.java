package com.tomirapaccioni.botplatform.subscription.application.scheduler;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.subscription.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.NotificationClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Scheduler de mantenimiento de suscripciones.
 *
 * Job 1: Downgrade automatico de suscripciones expiradas (PAID -> FREE).
 *   - Frecuencia: por defecto cada hora (configurable via app.subscription.scheduler.expiration-cron).
 *   - Busca subs con endDate < now y status en (ACTIVE, TRIAL, PAST_DUE).
 *   - Las marca EXPIRED + plan FREE.
 *   - Publica evento + audit + notificacion al user.
 *
 * Job 2: Detection de subscripciones en TRIAL que vencen pronto (proximas 48h).
 *   - Notifica al usuario para upgrade antes de la expiracion.
 *
 * SAFE PARA MULTIPLES INSTANCIAS: en HA, este scheduler debe ejecutarse en una
 * sola replica. Por ahora asume single-instance. Para multi-instancia usar
 * ShedLock o coordinacion via Redis (TODO BLOQUE 7).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionExpirationScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final NotificationClient notificationClient;
    private final AuditClient auditClient;
    private final PlatformEventPublisher platformEventPublisher;

    /**
     * Por default corre cada hora (en el minuto 5 para evitar colision con cambios de hora).
     * Configurable con SUBSCRIPTION_EXPIRATION_CRON env var.
     */
    @Scheduled(cron = "${app.subscription.scheduler.expiration-cron:0 5 * * * *}")
    @Transactional
    public void processExpiredSubscriptions() {
        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionStatus> active = List.of(
                SubscriptionStatus.ACTIVE,
                SubscriptionStatus.TRIAL,
                SubscriptionStatus.PAST_DUE
        );

        List<Subscription> expired = subscriptionRepository.findExpiredButStillActive(now, active);
        if (expired.isEmpty()) {
            log.debug("[scheduler] No hay suscripciones para procesar (endDate < {})", now);
            return;
        }

        log.info("[scheduler] Procesando {} suscripciones expiradas", expired.size());

        for (Subscription sub : expired) {
            try {
                SubscriptionPlan previousPlan = sub.getPlan();
                SubscriptionStatus previousStatus = sub.getStatus();

                sub.setStatus(SubscriptionStatus.EXPIRED);
                sub.setPlan(SubscriptionPlan.FREE);
                subscriptionRepository.save(sub);

                log.info("[scheduler] Suscripcion expirada userId={} plan={}->FREE status={}->EXPIRED endDate={}",
                        sub.getUserId(), previousPlan, previousStatus, sub.getEndDate());

                publishExpirationEvents(sub, previousPlan);
                notifyUser(sub, previousPlan);
            } catch (Exception e) {
                log.error("[scheduler] Error procesando subscription id={} userId={}: {}",
                        sub.getId(), sub.getUserId(), e.getMessage(), e);
                // Continua con la siguiente; el job vuelve a correr la proxima hora.
            }
        }
    }

    private void publishExpirationEvents(Subscription sub, SubscriptionPlan previousPlan) {
        try {
            auditClient.record(sub.getUserId(), "SUBSCRIPTION_EXPIRED",
                    "subscription", String.valueOf(sub.getId()),
                    "{\"previousPlan\":\"" + previousPlan + "\",\"newPlan\":\"FREE\"}");
        } catch (Exception e) {
            log.warn("[scheduler] Audit falló para subscription id={}: {}", sub.getId(), e.getMessage());
        }
        try {
            // platformEventPublisher es no-op si RabbitMQ esta deshabilitado.
            platformEventPublisher.publish(EventType.SUBSCRIPTION_EXPIRED, sub.getUserId(), Map.of(
                    "subscriptionId", sub.getId(),
                    "previousPlan", previousPlan.name(),
                    "newPlan", "FREE"
            ));
        } catch (Exception e) {
            log.warn("[scheduler] Event publish falló para subscription id={}: {}", sub.getId(), e.getMessage());
        }
    }

    private void notifyUser(Subscription sub, SubscriptionPlan previousPlan) {
        try {
            notificationClient.notifySubscriptionExpired(sub.getUserId(), previousPlan.name());
        } catch (Exception e) {
            log.warn("[scheduler] Notification falló para subscription id={}: {}", sub.getId(), e.getMessage());
        }
    }
}
