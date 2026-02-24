package com.tomirapaccioni.botplatform.notification.application.service;

import com.tomirapaccioni.botplatform.notification.application.dto.*;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.util.Map;

/**
 * Envía emails usando plantillas (EmailTemplateService) y JavaMailSender.
 * Soporta modo console (solo log) y SMTP con cuerpo HTML.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EmailSenderService {

    private final JavaMailSender mailSender;
    private final EmailTemplateService emailTemplateService;

    @Value("${app.email.from:noreply@botplatform.com}")
    private String fromEmail;

    @Value("${app.email.enabled:true}")
    private boolean emailEnabled;

    @Value("${app.email.mode:smtp}")
    private String emailMode;

    @Value("${app.frontend.base-url:https://app.botplatform.com}")
    private String frontendBaseUrl;

    private boolean isConsoleMode() {
        return "console".equalsIgnoreCase(emailMode);
    }

    public boolean sendVerification(VerificationRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Verificación (deshabilitado) -> {}", req.getTo());
            return true;
        }
        Map<String, Object> ctx = Map.of("name", req.getName(), "verificationUrl", req.getVerificationUrl());
        EmailContent content = emailTemplateService.render(NotificationType.VERIFY_EMAIL, ctx);
        return sendHtml(req.getTo(), content, "Verificación", req.getVerificationUrl());
    }

    public boolean sendPasswordReset(PasswordResetRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Restablecer contraseña (deshabilitado) -> {}", req.getTo());
            return true;
        }
        Map<String, Object> ctx = Map.of("name", req.getName(), "resetUrl", req.getResetUrl());
        EmailContent content = emailTemplateService.render(NotificationType.RESET_PASSWORD, ctx);
        return sendHtml(req.getTo(), content, "Password reset", req.getResetUrl());
    }

    public boolean sendWelcome(WelcomeRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Bienvenida (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String dashboardUrl = req.getDashboardUrl() != null ? req.getDashboardUrl() : frontendBaseUrl + "/dashboard";
        Map<String, Object> ctx = Map.of("name", req.getName(), "dashboardUrl", dashboardUrl);
        EmailContent content = emailTemplateService.render(NotificationType.WELCOME, ctx);
        return sendHtml(req.getTo(), content, "Bienvenida", null);
    }

    public boolean sendSubscriptionActivated(SubscriptionActivatedRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Suscripción activada (deshabilitado) -> {}", req.getTo());
            return true;
        }
        Map<String, Object> ctx = Map.of("name", req.getName(), "plan", req.getPlan() != null ? req.getPlan() : "");
        EmailContent content = emailTemplateService.render(NotificationType.SUBSCRIPTION_ACTIVATED, ctx);
        return sendHtml(req.getTo(), content, "Suscripción activada", null);
    }

    public boolean sendPaymentFailed(PaymentFailedRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Pago fallido (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String paymentUrl = req.getPaymentUrl() != null ? req.getPaymentUrl() : frontendBaseUrl + "/subscription";
        Map<String, Object> ctx = Map.of("name", req.getName(), "plan", req.getPlan() != null ? req.getPlan() : "", "paymentUrl", paymentUrl);
        EmailContent content = emailTemplateService.render(NotificationType.PAYMENT_FAILED, ctx);
        return sendHtml(req.getTo(), content, "Pago fallido", paymentUrl);
    }

    public boolean sendMessageLimit(MessageLimitRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Límite mensajes (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String dashboardUrl = req.getDashboardUrl() != null ? req.getDashboardUrl() : frontendBaseUrl + "/dashboard";
        Map<String, Object> ctx = Map.of(
            "name", req.getName(),
            "currentCount", req.getCurrentCount() != null ? req.getCurrentCount() : 0,
            "limit", req.getLimit() != null ? req.getLimit() : 0,
            "usagePercentage", req.getUsagePercentage() != null ? req.getUsagePercentage() : 0.0,
            "limitReached", req.getUsagePercentage() != null && req.getUsagePercentage() >= 100.0,
            "dashboardUrl", dashboardUrl
        );
        EmailContent content = emailTemplateService.render(NotificationType.MESSAGE_LIMIT, ctx);
        return sendHtml(req.getTo(), content, "Límite mensajes", dashboardUrl);
    }

    private boolean sendHtml(String to, EmailContent content, String logType, String linkUrl) {
        if (isConsoleMode()) {
            log.warn("[EMAIL CONSOLE] {} -> {} | Asunto: {} | Link: {}", logType, to, content.getSubject(), linkUrl);
            return true;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(content.getSubject());
            helper.setText(content.getHtmlBody(), true);
            mailSender.send(message);
            log.info("Email enviado: {} -> {}", logType, to);
            return true;
        } catch (MessagingException e) {
            log.error("Error enviando email {} a {}: {}", logType, to, e.getMessage(), e);
            return false;
        }
    }
}
