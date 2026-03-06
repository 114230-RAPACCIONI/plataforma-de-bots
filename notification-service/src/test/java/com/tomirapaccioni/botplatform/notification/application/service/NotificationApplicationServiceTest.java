package com.tomirapaccioni.botplatform.notification.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.notification.application.dto.*;
import com.tomirapaccioni.botplatform.notification.domain.Channel;
import com.tomirapaccioni.botplatform.notification.domain.NotificationRecord;
import com.tomirapaccioni.botplatform.notification.domain.NotificationStatus;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import com.tomirapaccioni.botplatform.notification.infrastructure.persistence.NotificationRecordRepository;
import com.tomirapaccioni.botplatform.notification.infrastructure.retry.Sleeper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationApplicationService")
class NotificationApplicationServiceTest {

    @Mock
    private NotificationRecordRepository repository;
    @Mock
    private EmailSenderService emailSenderService;
    @Mock
    private EmailTemplateService emailTemplateService;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private Sleeper sleeper;

    @InjectMocks
    private NotificationApplicationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "maxRetryAttempts", 2);
        ReflectionTestUtils.setField(service, "retryDelayMs", 0L);
    }

    private void stubRepositorySaveReturnsSameEntityAssigningId() {
        when(repository.save(any(NotificationRecord.class))).thenAnswer(invocation -> {
            NotificationRecord record = invocation.getArgument(0);
            // Devolver una COPIA para que mutaciones posteriores no afecten argumentos ya capturados
            NotificationRecord copy = NotificationRecord.builder()
                    .id(record.getId() != null ? record.getId() : 1L)
                    .type(record.getType())
                    .channel(record.getChannel())
                    .recipient(record.getRecipient())
                    .subject(record.getSubject())
                    .payloadJson(record.getPayloadJson())
                    .status(record.getStatus())
                    .createdAt(record.getCreatedAt())
                    .sentAt(record.getSentAt())
                    .failureReason(record.getFailureReason())
                    .retryCount(record.getRetryCount())
                    .idempotencyKey(record.getIdempotencyKey())
                    .build();
            return copy;
        });
    }

    @Test
    @DisplayName("sendVerification - éxito en primer intento")
    void sendVerification_success_firstAttempt() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test User");
        req.setVerificationUrl("https://app.com/verify?token=abc");

        when(emailSenderService.sendVerification(req)).thenReturn(true);

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isTrue();

        ArgumentCaptor<NotificationRecord> recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(repository, atLeast(2)).save(recordCaptor.capture());
        NotificationRecord updated = recordCaptor.getAllValues().get(recordCaptor.getAllValues().size() - 1);
        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("sendVerification - fallo en primer intento, éxito en segundo")
    void sendVerification_failFirstThenSuccess() throws InterruptedException {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        when(emailSenderService.sendVerification(req)).thenReturn(false).thenReturn(true);

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isTrue();
        verify(emailSenderService, times(2)).sendVerification(req);
        verify(sleeper).sleep(0L);
    }

    @Test
    @DisplayName("sendVerification - fallo en todos los intentos")
    void sendVerification_allAttemptsFail() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        when(emailSenderService.sendVerification(req)).thenReturn(false);

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isFalse();
        verify(emailSenderService, times(2)).sendVerification(req);
        ArgumentCaptor<NotificationRecord> recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(repository, atLeast(2)).save(recordCaptor.capture());
        NotificationRecord updated = recordCaptor.getAllValues().get(recordCaptor.getAllValues().size() - 1);
        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(updated.getFailureReason()).contains("Max retries");
    }

    @Test
    @DisplayName("sendMessageLimit - usa getSubjectFor de EmailTemplateService")
    void sendMessageLimit_usesEmailTemplateServiceForSubject() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        MessageLimitRequest req = new MessageLimitRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setCurrentCount(95);
        req.setLimit(100);
        req.setUsagePercentage(95.0);
        req.setDashboardUrl("https://app.com/dashboard");

        when(emailTemplateService.getSubjectFor(eq(NotificationType.MESSAGE_LIMIT), any(Map.class)))
                .thenReturn("Advertencia: Cerca del límite de mensajes - Bot Platform");
        when(emailSenderService.sendMessageLimit(req)).thenReturn(true);

        // When
        boolean result = service.sendMessageLimit(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService).getSubjectFor(eq(NotificationType.MESSAGE_LIMIT), argThat(m ->
                Boolean.FALSE.equals(m.get("limitReached"))));
    }

    @Test
    @DisplayName("sendMessageLimit - limitReached true cuando usagePercentage >= 100")
    void sendMessageLimit_limitReachedWhenUsage100() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        MessageLimitRequest req = new MessageLimitRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setCurrentCount(100);
        req.setLimit(100);
        req.setUsagePercentage(100.0);

        when(emailTemplateService.getSubjectFor(eq(NotificationType.MESSAGE_LIMIT), any(Map.class)))
                .thenReturn("Límite de mensajes alcanzado - Bot Platform");
        when(emailSenderService.sendMessageLimit(req)).thenReturn(true);

        // When
        boolean result = service.sendMessageLimit(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService).getSubjectFor(eq(NotificationType.MESSAGE_LIMIT), argThat(m ->
                Boolean.TRUE.equals(m.get("limitReached"))));
    }

    @Test
    @DisplayName("sendPasswordReset - crea record y envía correctamente")
    void sendPasswordReset_createsRecordAndSends() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        PasswordResetRequest req = new PasswordResetRequest();
        req.setTo("user@test.com");
        req.setName("User");
        req.setResetUrl("https://app.com/reset?token=xyz");

        when(emailSenderService.sendPasswordReset(req)).thenReturn(true);

        // When
        boolean result = service.sendPasswordReset(req);

        // Then
        assertThat(result).isTrue();
        ArgumentCaptor<NotificationRecord> recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(repository, times(2)).save(recordCaptor.capture());

        NotificationRecord created = recordCaptor.getAllValues().get(0);
        NotificationRecord updated = recordCaptor.getAllValues().get(1);

        assertThat(created.getType()).isEqualTo(NotificationType.RESET_PASSWORD);
        assertThat(created.getRecipient()).isEqualTo("user@test.com");
        assertThat(created.getSubject()).isEqualTo("Restablecer contraseña - Bot Platform");
        assertThat(created.getStatus()).isEqualTo(NotificationStatus.PENDING);

        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("sendSubscriptionActivated - crea record y envía correctamente")
    void sendSubscriptionActivated_createsRecordAndSends() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        SubscriptionActivatedRequest req = new SubscriptionActivatedRequest();
        req.setTo("user@test.com");
        req.setName("User");
        req.setPlan("Pro");
        req.setDashboardUrl("https://app.com/dashboard");

        when(emailSenderService.sendSubscriptionActivated(req)).thenReturn(true);

        // When
        boolean result = service.sendSubscriptionActivated(req);

        // Then
        assertThat(result).isTrue();
        ArgumentCaptor<NotificationRecord> recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(repository, times(2)).save(recordCaptor.capture());

        NotificationRecord created = recordCaptor.getAllValues().get(0);
        NotificationRecord updated = recordCaptor.getAllValues().get(1);

        assertThat(created.getType()).isEqualTo(NotificationType.SUBSCRIPTION_ACTIVATED);
        assertThat(created.getRecipient()).isEqualTo("user@test.com");
        assertThat(created.getSubject()).isEqualTo("Suscripción activada - Bot Platform");
        assertThat(created.getStatus()).isEqualTo(NotificationStatus.PENDING);

        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("sendPaymentFailed - crea record y envía correctamente")
    void sendPaymentFailed_createsRecordAndSends() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        PaymentFailedRequest req = new PaymentFailedRequest();
        req.setTo("user@test.com");
        req.setName("User");
        req.setPlan("Pro");
        req.setPaymentUrl("https://app.com/subscription");

        when(emailSenderService.sendPaymentFailed(req)).thenReturn(true);

        // When
        boolean result = service.sendPaymentFailed(req);

        // Then
        assertThat(result).isTrue();
        ArgumentCaptor<NotificationRecord> recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(repository, times(2)).save(recordCaptor.capture());

        NotificationRecord created = recordCaptor.getAllValues().get(0);
        NotificationRecord updated = recordCaptor.getAllValues().get(1);

        assertThat(created.getType()).isEqualTo(NotificationType.PAYMENT_FAILED);
        assertThat(created.getRecipient()).isEqualTo("user@test.com");
        assertThat(created.getSubject()).isEqualTo("Pago fallido - Bot Platform");
        assertThat(created.getStatus()).isEqualTo(NotificationStatus.PENDING);

        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("sendWelcome - crea record y envía correctamente")
    void sendWelcome_createsRecordAndSends() {
        // Given
        stubRepositorySaveReturnsSameEntityAssigningId();
        WelcomeRequest req = new WelcomeRequest();
        req.setTo("new@test.com");
        req.setName("New User");
        req.setDashboardUrl("https://app.com/dashboard");

        when(emailSenderService.sendWelcome(req)).thenReturn(true);

        // When
        boolean result = service.sendWelcome(req);

        // Then
        assertThat(result).isTrue();
        ArgumentCaptor<NotificationRecord> recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(repository, times(2)).save(recordCaptor.capture());

        NotificationRecord created = recordCaptor.getAllValues().get(0);
        NotificationRecord updated = recordCaptor.getAllValues().get(1);

        assertThat(created.getType()).isEqualTo(NotificationType.WELCOME);
        assertThat(created.getRecipient()).isEqualTo("new@test.com");
        assertThat(created.getSubject()).isNotNull();
        assertThat(created.getSubject()).contains("Bienvenido");
        assertThat(created.getStatus()).isEqualTo(NotificationStatus.PENDING);

        assertThat(updated.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("toJson (ReflectionTestUtils) - objeto válido retorna JSON")
    void toJson_validObject_returnsJson() throws Exception {
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"to\":\"a@b.com\"}");
        VerificationRequest req = new VerificationRequest();
        req.setTo("a@b.com");
        req.setName("X");
        req.setVerificationUrl("url");

        String result = (String) ReflectionTestUtils.invokeMethod(service, "toJson", req);

        assertThat(result).isEqualTo("{\"to\":\"a@b.com\"}");
    }
}
