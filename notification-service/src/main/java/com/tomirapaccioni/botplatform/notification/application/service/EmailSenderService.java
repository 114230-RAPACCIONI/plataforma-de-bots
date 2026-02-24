package com.tomirapaccioni.botplatform.notification.application.service;

import com.tomirapaccioni.botplatform.notification.application.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailSenderService {

    private final JavaMailSender mailSender;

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
        String body = String.format(
                "Hola %s,\n\nGracias por registrarte en Bot Platform.\n\n" +
                "Por favor, verifica tu email haciendo clic en:\n%s\n\n" +
                "Si no creaste esta cuenta, ignora este email.\n\nSaludos,\nBot Platform",
                req.getName(), req.getVerificationUrl());
        return send(req.getTo(), "Verifica tu email - Bot Platform", body, "Verificación", req.getVerificationUrl());
    }

    public boolean sendPasswordReset(PasswordResetRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Restablecer contraseña (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String body = String.format(
                "Hola %s,\n\nRecibimos una solicitud para restablecer tu contraseña.\n\n" +
                "Hacé clic en el siguiente enlace (válido por 1 hora):\n%s\n\n" +
                "Si no solicitaste este cambio, ignorá este email. Tu contraseña no se modificará.\n\nSaludos,\nBot Platform",
                req.getName(), req.getResetUrl());
        return send(req.getTo(), "Restablecer contraseña - Bot Platform", body, "Password reset", req.getResetUrl());
    }

    public boolean sendWelcome(WelcomeRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Bienvenida (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String dashboardUrl = req.getDashboardUrl() != null ? req.getDashboardUrl() : frontendBaseUrl + "/dashboard";
        String body = String.format(
                "Hola %s,\n\n¡Bienvenido a Bot Platform!\n\n" +
                "Tu cuenta está verificada. Accede al dashboard: %s\n\nSaludos,\nBot Platform",
                req.getName(), dashboardUrl);
        return send(req.getTo(), "¡Bienvenido a Bot Platform!", body, "Bienvenida", null);
    }

    public boolean sendSubscriptionActivated(SubscriptionActivatedRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Suscripción activada (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String body = String.format(
                "Hola %s,\n\nTu suscripción al plan %s ha sido activada.\n\nSaludos,\nBot Platform",
                req.getName(), req.getPlan());
        return send(req.getTo(), "Suscripción activada - Bot Platform", body, "Suscripción activada", null);
    }

    public boolean sendPaymentFailed(PaymentFailedRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Pago fallido (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String paymentUrl = req.getPaymentUrl() != null ? req.getPaymentUrl() : frontendBaseUrl + "/subscription";
        String body = String.format(
                "Hola %s,\n\nEl pago de tu plan %s ha fallado. Actualiza tu método de pago: %s\n\nSaludos,\nBot Platform",
                req.getName(), req.getPlan(), paymentUrl);
        return send(req.getTo(), "Pago fallido - Bot Platform", body, "Pago fallido", paymentUrl);
    }

    public boolean sendMessageLimit(MessageLimitRequest req) {
        if (!emailEnabled) {
            log.info("[EMAIL] Límite mensajes (deshabilitado) -> {}", req.getTo());
            return true;
        }
        String dashboardUrl = req.getDashboardUrl() != null ? req.getDashboardUrl() : frontendBaseUrl + "/dashboard";
        String subject;
        String body;
        if (req.getUsagePercentage() >= 100.0) {
            subject = "Límite de mensajes alcanzado - Bot Platform";
            body = String.format(
                    "Hola %s,\n\nHas alcanzado el límite (%d mensajes/mes). Usados: %d / %d.\nActualiza tu plan: %s\n\nSaludos,\nBot Platform",
                    req.getName(), req.getLimit(), req.getCurrentCount(), req.getLimit(), dashboardUrl);
        } else {
            subject = "Advertencia: Cerca del límite de mensajes - Bot Platform";
            body = String.format(
                    "Hola %s,\n\nHas usado el %.0f%% de tu límite (%d / %d). Dashboard: %s\n\nSaludos,\nBot Platform",
                    req.getName(), req.getUsagePercentage(), req.getCurrentCount(), req.getLimit(), dashboardUrl);
        }
        return send(req.getTo(), subject, body, "Límite mensajes", dashboardUrl);
    }

    private boolean send(String to, String subject, String body, String logType, String linkUrl) {
        if (isConsoleMode()) {
            log.warn("[EMAIL CONSOLE] {} -> {} | Asunto: {} | Link: {}", logType, to, subject, linkUrl);
            return true;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("Email enviado: {} -> {}", logType, to);
            return true;
        } catch (Exception e) {
            log.error("Error enviando email {} a {}: {}", logType, to, e.getMessage(), e);
            return false;
        }
    }
}
