package com.tomirapaccioni.botplatform.identity.infrastructure.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Cliente HTTP para notification-service (email de verificación tras registro).
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class NotificationServiceClient {

    private final RestTemplate restTemplate;

    @Value("${app.notification.url:}")
    private String notificationUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    public boolean isConfigured() {
        return notificationUrl != null && !notificationUrl.isBlank();
    }

    private String base() {
        return notificationUrl.trim().replaceAll("/$", "");
    }

    private HttpHeaders internalHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            h.set("X-Internal-Key", internalKey);
        }
        return h;
    }

    /**
     * Envía el email de verificación con el enlace que incluye el token.
     */
    public boolean sendVerificationEmail(String to, String name, String verificationUrl) {
        if (!isConfigured()) {
            log.warn("notification-service URL no configurada; no se envía email de verificación");
            return false;
        }
        try {
            Map<String, String> body = Map.of(
                    "to", to,
                    "name", name,
                    "verificationUrl", verificationUrl);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, internalHeaders());
            ResponseEntity<Map> resp = restTemplate.exchange(
                    base() + "/api/notifications/verification",
                    HttpMethod.POST,
                    entity,
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Boolean sent = (Boolean) resp.getBody().get("sent");
                if (Boolean.TRUE.equals(sent)) {
                    log.info("Email de verificación enviado a {}", to);
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            log.warn("Error enviando email de verificación: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Envía el email para restablecer contraseña con el enlace que incluye el token.
     */
    public boolean sendPasswordResetEmail(String to, String name, String resetUrl) {
        if (!isConfigured()) {
            log.warn("notification-service URL no configurada; no se envía email de restablecer contraseña");
            return false;
        }
        try {
            Map<String, String> body = Map.of(
                    "to", to,
                    "name", name != null ? name : "",
                    "resetUrl", resetUrl);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, internalHeaders());
            ResponseEntity<Map> resp = restTemplate.exchange(
                    base() + "/api/notifications/password-reset",
                    HttpMethod.POST,
                    entity,
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Boolean sent = (Boolean) resp.getBody().get("sent");
                if (Boolean.TRUE.equals(sent)) {
                    log.info("Email de restablecer contraseña enviado a {}", to);
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            log.warn("Error enviando email de restablecer contraseña: {}", e.getMessage());
            return false;
        }
    }
}
