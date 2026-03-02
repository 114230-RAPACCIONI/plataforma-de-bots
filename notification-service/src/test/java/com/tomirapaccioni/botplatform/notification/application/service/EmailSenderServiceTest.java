package com.tomirapaccioni.botplatform.notification.application.service;

import com.tomirapaccioni.botplatform.notification.application.dto.*;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.MailSendException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("EmailSenderService")
class EmailSenderServiceTest {

    @Mock
    private JavaMailSender mailSender;
    @Mock
    private EmailTemplateService emailTemplateService;

    private EmailSenderService service;

    @BeforeEach
    void setUp() {
        service = new EmailSenderService(mailSender, emailTemplateService);
        ReflectionTestUtils.setField(service, "fromEmail", "noreply@test.com");
        ReflectionTestUtils.setField(service, "emailEnabled", true);
        ReflectionTestUtils.setField(service, "emailMode", "console");
        ReflectionTestUtils.setField(service, "frontendBaseUrl", "http://localhost:4200");
    }

    @Test
    @DisplayName("sendVerification - email disabled retorna true sin enviar")
    void sendVerification_emailDisabled_returnsTrueWithoutSending() {
        // Given
        ReflectionTestUtils.setField(service, "emailEnabled", false);
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService, never()).render(any(), any());
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("sendVerification - modo console retorna true sin enviar SMTP")
    void sendVerification_consoleMode_returnsTrueWithoutSmtp() {
        // Given
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        EmailContent content = EmailContent.builder()
                .subject("Verifica tu email")
                .htmlBody("<p>Hola Test</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.VERIFY_EMAIL), anyMap())).thenReturn(content);

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService).render(eq(NotificationType.VERIFY_EMAIL), argThat(m ->
                m.get("name").equals("Test") && m.get("verificationUrl").equals("https://app.com/verify")));
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("sendVerification - modo SMTP envía correctamente")
    void sendVerification_smtpMode_sendsSuccessfully() {
        // Given
        ReflectionTestUtils.setField(service, "emailMode", "smtp");
        MimeMessage mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        EmailContent content = EmailContent.builder()
                .subject("Verifica tu email")
                .htmlBody("<p>Hola Test</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.VERIFY_EMAIL), anyMap())).thenReturn(content);

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isTrue();
        verify(mailSender).send(mimeMessage);
    }

    @Test
    @DisplayName("sendVerification - MessagingException retorna false")
    void sendVerification_messagingException_returnsFalse() {
        // Given
        ReflectionTestUtils.setField(service, "emailMode", "smtp");
        MimeMessage mimeMessage = new MimeMessage(Session.getDefaultInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP error")).when(mailSender).send(mimeMessage);

        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        EmailContent content = EmailContent.builder()
                .subject("Verifica")
                .htmlBody("<p>Hola</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.VERIFY_EMAIL), anyMap())).thenReturn(content);

        // When
        boolean result = service.sendVerification(req);

        // Then
        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("sendWelcome - usa dashboardUrl del request cuando está presente")
    void sendWelcome_usesRequestDashboardUrl() {
        // Given
        WelcomeRequest req = new WelcomeRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setDashboardUrl("https://custom.com/dashboard");

        EmailContent content = EmailContent.builder()
                .subject("Bienvenida")
                .htmlBody("<p>Hola</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.WELCOME), anyMap())).thenReturn(content);

        // When
        service.sendWelcome(req);

        // Then
        verify(emailTemplateService).render(eq(NotificationType.WELCOME), argThat(m ->
                "https://custom.com/dashboard".equals(m.get("dashboardUrl"))));
    }

    @Test
    @DisplayName("sendWelcome - usa frontendBaseUrl cuando dashboardUrl es null")
    void sendWelcome_usesFrontendBaseUrlWhenDashboardNull() {
        // Given
        WelcomeRequest req = new WelcomeRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setDashboardUrl(null);

        EmailContent content = EmailContent.builder()
                .subject("Bienvenida")
                .htmlBody("<p>Hola</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.WELCOME), anyMap())).thenReturn(content);

        // When
        service.sendWelcome(req);

        // Then
        verify(emailTemplateService).render(eq(NotificationType.WELCOME), argThat(m ->
                "http://localhost:4200/dashboard".equals(m.get("dashboardUrl"))));
    }

    @Test
    @DisplayName("sendPasswordReset - modo console renderiza RESET_PASSWORD y no envía SMTP")
    void sendPasswordReset_consoleMode_rendersTemplateAndDoesNotSendSmtp() {
        // Given
        PasswordResetRequest req = new PasswordResetRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setResetUrl("https://app.com/reset?token=xyz");

        EmailContent content = EmailContent.builder()
                .subject("Restablecer contraseña - Bot Platform")
                .htmlBody("<p>Reset</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.RESET_PASSWORD), anyMap())).thenReturn(content);

        // When
        boolean result = service.sendPasswordReset(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService).render(eq(NotificationType.RESET_PASSWORD), argThat(m ->
                "Test".equals(m.get("name")) && "https://app.com/reset?token=xyz".equals(m.get("resetUrl"))));
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("sendSubscriptionActivated - plan null cae a string vacío")
    void sendSubscriptionActivated_planNull_fallsBackToEmptyString() {
        // Given
        SubscriptionActivatedRequest req = new SubscriptionActivatedRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setPlan(null); // cubrir rama defensiva

        EmailContent content = EmailContent.builder()
                .subject("Suscripción activada - Bot Platform")
                .htmlBody("<p>OK</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.SUBSCRIPTION_ACTIVATED), anyMap())).thenReturn(content);

        // When
        boolean result = service.sendSubscriptionActivated(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService).render(eq(NotificationType.SUBSCRIPTION_ACTIVATED), argThat(m ->
                "Test".equals(m.get("name")) && "".equals(m.get("plan"))));
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("sendPaymentFailed - paymentUrl null usa frontendBaseUrl/subscription")
    void sendPaymentFailed_paymentUrlNull_usesFrontendBaseUrlSubscription() {
        // Given
        PaymentFailedRequest req = new PaymentFailedRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setPlan("Pro");
        req.setPaymentUrl(null); // cubrir rama fallback

        EmailContent content = EmailContent.builder()
                .subject("Pago fallido - Bot Platform")
                .htmlBody("<p>Fail</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.PAYMENT_FAILED), anyMap())).thenReturn(content);

        // When
        boolean result = service.sendPaymentFailed(req);

        // Then
        assertThat(result).isTrue();
        verify(emailTemplateService).render(eq(NotificationType.PAYMENT_FAILED), argThat(m ->
                "Test".equals(m.get("name")) &&
                        "Pro".equals(m.get("plan")) &&
                        "http://localhost:4200/subscription".equals(m.get("paymentUrl"))));
        verifyNoInteractions(mailSender);
    }

    @Test
    @DisplayName("sendMessageLimit - construye contexto con limitReached")
    void sendMessageLimit_buildsContextWithLimitReached() {
        // Given
        MessageLimitRequest req = new MessageLimitRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setCurrentCount(100);
        req.setLimit(100);
        req.setUsagePercentage(100.0);
        req.setDashboardUrl("https://app.com/dashboard");

        EmailContent content = EmailContent.builder()
                .subject("Límite alcanzado")
                .htmlBody("<p>Límite</p>")
                .build();
        when(emailTemplateService.render(eq(NotificationType.MESSAGE_LIMIT), anyMap())).thenReturn(content);

        // When
        service.sendMessageLimit(req);

        // Then
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(emailTemplateService).render(eq(NotificationType.MESSAGE_LIMIT), captor.capture());
        Map<String, Object> ctx = captor.getValue();
        assertThat(ctx.get("limitReached")).isEqualTo(true);
        assertThat(ctx.get("currentCount")).isEqualTo(100);
        assertThat(ctx.get("limit")).isEqualTo(100);
        assertThat(ctx.get("usagePercentage")).isEqualTo(100.0);
    }
}
