package com.tomirapaccioni.botplatform.notification.application.service;

import com.tomirapaccioni.botplatform.notification.application.dto.EmailContent;
import com.tomirapaccioni.botplatform.notification.domain.NotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;
import java.util.Map;

/**
 * Renderiza plantillas Thymeleaf por tipo de notificación. Devuelve asunto y cuerpo HTML.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class EmailTemplateService {

    private final TemplateEngine templateEngine;

    public EmailContent render(NotificationType type, Map<String, Object> variables) {
        String templateName = templateName(type);
        Context context = new Context(Locale.forLanguageTag("es"));
        if (variables != null) {
            variables.forEach(context::setVariable);
        }
        String htmlBody = templateEngine.process(templateName, context);
        String subject = subjectFor(type, variables);
        return EmailContent.builder().subject(subject).htmlBody(htmlBody).build();
    }

    /**
     * Obtiene el subject para un tipo de notificación. Útil para unificar lógica
     * (ej. MESSAGE_LIMIT) entre NotificationApplicationService y render.
     */
    public String getSubjectFor(NotificationType type, Map<String, Object> variables) {
        return subjectFor(type, variables);
    }

    private static String templateName(NotificationType type) {
        return switch (type) {
            case VERIFY_EMAIL -> "email/verify-email";
            case RESET_PASSWORD -> "email/reset-password";
            case WELCOME -> "email/welcome";
            case SUBSCRIPTION_ACTIVATED -> "email/subscription-activated";
            case PAYMENT_FAILED -> "email/payment-failed";
            case MESSAGE_LIMIT -> "email/message-limit";
            case ACCOUNT_LOCKED -> "email/account-locked";
        };
    }

    private static String subjectFor(NotificationType type, Map<String, Object> variables) {
        return switch (type) {
            case VERIFY_EMAIL -> "Verifica tu email - Bot Platform";
            case RESET_PASSWORD -> "Restablecer contraseña - Bot Platform";
            case WELCOME -> "¡Bienvenido a Bot Platform!";
            case SUBSCRIPTION_ACTIVATED -> "Suscripción activada - Bot Platform";
            case PAYMENT_FAILED -> "Pago fallido - Bot Platform";
            case MESSAGE_LIMIT -> (variables != null && Boolean.TRUE.equals(variables.get("limitReached")))
                ? "Límite de mensajes alcanzado - Bot Platform"
                : "Advertencia: Cerca del límite de mensajes - Bot Platform";
            case ACCOUNT_LOCKED -> "Cuenta bloqueada - Bot Platform";
        };
    }
}
