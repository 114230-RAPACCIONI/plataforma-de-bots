package com.tomirapaccioni.botplatform.identity.application.service.impl;

import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.identity.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.identity.application.service.GdprService;
import com.tomirapaccioni.botplatform.identity.application.service.RefreshTokenService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.AuditClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GdprServiceImpl implements GdprService {

    private static final String DELETED_DOMAIN = "@deleted.local";

    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final PlatformEventPublisher platformEventPublisher;
    private final AuditClient auditClient;

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> exportPersonalData(Long userId) {
        User user = userService.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("email", user.getEmail());
        data.put("name", user.getName());
        data.put("company", user.getCompany());
        data.put("phone", user.getPhone());
        data.put("status", user.getStatus() != null ? user.getStatus().name() : null);
        data.put("createdAt", user.getCreatedAt());
        data.put("updatedAt", user.getUpdatedAt());
        data.put("emailVerified", user.getVerificationToken() == null
                && user.getStatus() == UserStatus.ACTIVE);
        // Nota: tokens, password hashes y secretos NO se exportan.
        try {
            auditClient.record(userId, "user.gdpr.export", "user", String.valueOf(userId), null);
        } catch (Exception ignored) {
            // Audit es best-effort; no romper el export si audit-service no responde.
        }
        return data;
    }

    @Override
    @Transactional
    public void deleteAccount(Long userId) {
        User user = userService.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        String anonymizedEmail = "deleted_" + user.getId() + DELETED_DOMAIN;
        user.setEmail(anonymizedEmail);
        user.setName("Cuenta eliminada");
        user.setCompany(null);
        user.setPhone(null);
        user.setStatus(UserStatus.INACTIVE);
        user.setVerificationToken(null);
        userService.save(user);

        // Revocar todas las sesiones del usuario para invalidar JWTs activos.
        int revoked = refreshTokenService.revokeAllForUser(userId);
        log.info("GDPR delete userId={}: cuenta anonimizada, {} refresh tokens revocados", userId, revoked);

        // Publicar evento para que otros servicios eliminen sus datos personales.
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("userId", userId);
            payload.put("reason", "gdpr_request");
            platformEventPublisher.publish(EventType.USER_DELETED, userId, payload);
        } catch (Exception e) {
            log.warn("No se pudo publicar user.deleted para userId={}: {}", userId, e.getMessage());
        }
        try {
            auditClient.record(userId, "user.gdpr.delete", "user", String.valueOf(userId), null);
        } catch (Exception ignored) {
            // best-effort
        }
    }
}
