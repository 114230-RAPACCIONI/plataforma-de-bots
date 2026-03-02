package com.tomirapaccioni.botplatform.notification.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.notification.application.dto.*;
import com.tomirapaccioni.botplatform.notification.domain.Channel;
import com.tomirapaccioni.botplatform.notification.domain.NotificationRecord;
import com.tomirapaccioni.botplatform.notification.domain.NotificationStatus;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import com.tomirapaccioni.botplatform.notification.application.service.EmailTemplateService;
import com.tomirapaccioni.botplatform.notification.infrastructure.persistence.NotificationRecordRepository;
import com.tomirapaccioni.botplatform.notification.infrastructure.retry.Sleeper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Orquesta el envío de notificaciones: persiste registro en PENDING, delega en el canal (email),
 * actualiza estado a SENT o FAILED. Mantiene el contrato actual (boolean) para no romper llamadores.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationApplicationService {

    private final NotificationRecordRepository repository;
    private final EmailSenderService emailSenderService;
    private final EmailTemplateService emailTemplateService;
    private final ObjectMapper objectMapper;
    private final Sleeper sleeper;

    @Value("${app.notification.retry.max-attempts:3}")
    private int maxRetryAttempts;
    @Value("${app.notification.retry.delay-ms:2000}")
    private long retryDelayMs;

    @Transactional
    public boolean sendVerification(VerificationRequest req) {
        NotificationRecord record = createRecord(NotificationType.VERIFY_EMAIL, req.getTo(), "Verifica tu email - Bot Platform", req);
        return sendWithRetry(record, () -> emailSenderService.sendVerification(req));
    }

    @Transactional
    public boolean sendPasswordReset(PasswordResetRequest req) {
        NotificationRecord record = createRecord(NotificationType.RESET_PASSWORD, req.getTo(), "Restablecer contraseña - Bot Platform", req);
        return sendWithRetry(record, () -> emailSenderService.sendPasswordReset(req));
    }

    @Transactional
    public boolean sendWelcome(WelcomeRequest req) {
        NotificationRecord record = createRecord(NotificationType.WELCOME, req.getTo(), "¡Bienvenido a Bot Platform!", req);
        return sendWithRetry(record, () -> emailSenderService.sendWelcome(req));
    }

    @Transactional
    public boolean sendSubscriptionActivated(SubscriptionActivatedRequest req) {
        NotificationRecord record = createRecord(NotificationType.SUBSCRIPTION_ACTIVATED, req.getTo(), "Suscripción activada - Bot Platform", req);
        return sendWithRetry(record, () -> emailSenderService.sendSubscriptionActivated(req));
    }

    @Transactional
    public boolean sendPaymentFailed(PaymentFailedRequest req) {
        NotificationRecord record = createRecord(NotificationType.PAYMENT_FAILED, req.getTo(), "Pago fallido - Bot Platform", req);
        return sendWithRetry(record, () -> emailSenderService.sendPaymentFailed(req));
    }

    @Transactional
    public boolean sendMessageLimit(MessageLimitRequest req) {
        Map<String, Object> vars = Map.of("limitReached", req.getUsagePercentage() >= 100.0);
        String subject = emailTemplateService.getSubjectFor(NotificationType.MESSAGE_LIMIT, vars);
        NotificationRecord record = createRecord(NotificationType.MESSAGE_LIMIT, req.getTo(), subject, req);
        return sendWithRetry(record, () -> emailSenderService.sendMessageLimit(req));
    }

    private boolean sendWithRetry(NotificationRecord record, Supplier<Boolean> sendAction) {
        for (int attempt = 0; attempt < maxRetryAttempts; attempt++) {
            boolean sent = sendAction.get();
            if (sent) {
                updateAfterSend(record, true, null);
                return true;
            }
            record.setRetryCount(attempt + 1);
            repository.save(record);
            log.warn("Send attempt failed id={} type={} attempt={}/{}", record.getId(), record.getType(), attempt + 1, maxRetryAttempts);
            if (attempt < maxRetryAttempts - 1) {
                try {
                    sleeper.sleep(retryDelayMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    updateAfterSend(record, false, "Interrupted");
                    return false;
                }
            }
        }
        updateAfterSend(record, false, "Max retries exceeded (" + maxRetryAttempts + ")");
        return false;
    }

    private NotificationRecord createRecord(NotificationType type, String recipient, String subject, Object payload) {
        String payloadJson = toJson(payload);
        NotificationRecord record = NotificationRecord.builder()
            .type(type)
            .channel(Channel.EMAIL)
            .recipient(recipient)
            .subject(subject)
            .payloadJson(payloadJson)
            .status(NotificationStatus.PENDING)
            .retryCount(0)
            .build();
        record = repository.save(record);
        log.info("NotificationRecord created id={} type={} recipient={} status=PENDING", record.getId(), type, recipient);
        return record;
    }

    private void updateAfterSend(NotificationRecord record, boolean sent, String failureReason) {
        record.setStatus(sent ? NotificationStatus.SENT : NotificationStatus.FAILED);
        record.setSentAt(sent ? Instant.now() : null);
        record.setFailureReason(sent ? null : (failureReason != null ? failureReason : "Send failed"));
        repository.save(record);
        log.info("NotificationRecord updated id={} status={}", record.getId(), record.getStatus());
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}
