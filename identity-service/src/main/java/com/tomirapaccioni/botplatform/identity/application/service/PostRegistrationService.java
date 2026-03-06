package com.tomirapaccioni.botplatform.identity.application.service;

import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.identity.application.dto.OnUserRegisteredRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.NotificationServiceClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.SubscriptionServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Lógica de negocio del post-registro: suscripción inicial, email de verificación y publicación del evento user.registered.
 * El controller solo valida y delega aquí.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PostRegistrationService {

    private final SubscriptionServiceClient subscriptionClient;
    private final NotificationServiceClient notificationClient;
    private final PlatformEventPublisher platformEventPublisher;

    @Value("${app.verification.base-url:http://localhost:8080}")
    private String verificationBaseUrl;

    /**
     * Ejecuta el flujo completo de post-registro: crear suscripción, enviar email de verificación y publicar user.registered.
     */
    public void completePostRegistration(OnUserRegisteredRequestDTO body) {
        if (subscriptionClient.isConfigured()) {
            subscriptionClient.createInitialSubscription(body.getUserId());
        } else {
            log.warn("subscription-service no configurada; no se crea suscripción inicial");
        }
        String verificationUrl = verificationBaseUrl.trim().replaceAll("/$", "") + "/api/auth/verify-email?token=" + body.getVerificationToken();
        if (notificationClient.isConfigured()) {
            notificationClient.sendVerificationEmail(body.getEmail(), body.getName(), verificationUrl);
        } else {
            log.warn("notification-service no configurada; no se envía email de verificación");
        }
        log.info("Post-registro completado para usuario {}: suscripción y email de verificación", body.getUserId());
        Map<String, Object> eventPayload = new HashMap<>();
        eventPayload.put("email", body.getEmail() != null ? body.getEmail() : "");
        eventPayload.put("name", body.getName() != null ? body.getName() : "");
        platformEventPublisher.publish(EventType.USER_REGISTERED, body.getUserId(), eventPayload);
    }
}
