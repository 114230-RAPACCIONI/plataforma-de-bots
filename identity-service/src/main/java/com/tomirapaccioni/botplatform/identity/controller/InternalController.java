package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.OnUserRegisteredRequestDTO;
import com.tomirapaccioni.botplatform.identity.application.service.OrganizationService;
import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRoleUtils;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.NotificationServiceClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.SubscriptionServiceClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Map;

/**
 * Endpoints internos: otros microservicios (X-Internal-Key) y post-registro (JWT).
 * En perfil prod/production, X-Internal-Key es obligatoria y debe coincidir con INTERNAL_KEY.
 */
@Slf4j
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
@Tag(name = "Interno", description = "Llamadas desde otros servicios y post-registro")
public class InternalController {

    private static final String[] PROD_PROFILES = {"prod", "production"};

    private final UserService userService;
    private final OrganizationService organizationService;
    private final SubscriptionServiceClient subscriptionClient;
    private final NotificationServiceClient notificationClient;
    private final Environment environment;

    @Value("${app.internal.key:}")
    private String internalKey;

    @Value("${app.verification.base-url:http://localhost:8080}")
    private String verificationBaseUrl;

    /**
     * Post-registro: el frontend llama con JWT tras registrar. Crea suscripción inicial y envía email de verificación.
     * Sustituye la llamada al monolito; el gateway enruta aquí.
     */
    @PostMapping("/on-user-registered")
    @Operation(summary = "Post-registro: crear suscripción inicial y enviar email de verificación")
    public ResponseEntity<?> onUserRegistered(@Valid @RequestBody OnUserRegisteredRequestDTO body) {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (!(principal instanceof Long currentUserId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        if (!currentUserId.equals(body.getUserId())) {
            log.warn("on-user-registered: userId del body no coincide con JWT: body={}, JWT={}", body.getUserId(), currentUserId);
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "El userId no coincide con el usuario autenticado"));
        }

        try {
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
            return ResponseEntity.ok(Map.of("status", "ok", "message", "Suscripción creada y email enviado"));
        } catch (Exception e) {
            log.error("Error en on-user-registered para usuario {}: {}", body.getUserId(), e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al crear suscripción o enviar email: " + e.getMessage()));
        }
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Obtener usuario por ID (email, name para notificaciones)")
    public ResponseEntity<?> getUserById(
            @PathVariable Long userId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidInternalKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return userService.findById(userId)
                .map(user -> ResponseEntity.ok(Map.of(
                        "id", user.getId(),
                        "email", user.getEmail() != null ? user.getEmail() : "",
                        "name", user.getName() != null ? user.getName() : ""
                )))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Verificación de membresía para bot-catalog, api-key, etc. Retorna 200 + role si el usuario tiene al menos minRole.
     */
    @GetMapping("/organizations/check-member")
    @Operation(summary = "Comprobar si usuario tiene rol mínimo en organización (X-Internal-Key)")
    public ResponseEntity<?> checkMember(
            @RequestParam Long organizationId,
            @RequestParam Long userId,
            @RequestParam(defaultValue = "VIEWER") OrganizationRole minRole,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidInternalKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return organizationService.getMembership(organizationId, userId)
                .filter(m -> OrganizationRoleUtils.roleAtLeast(m.getRole(), minRole))
                .map(m -> ResponseEntity.ok(Map.of("role", m.getRole().name())))
                .orElse(ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Not a member or insufficient role")));
    }

    /**
     * En prod: INTERNAL_KEY debe estar definida y el header debe coincidir; si no → 401.
     * En dev: si app.internal.key está vacía, se acepta cualquier petición (para facilitar pruebas).
     */
    private boolean isValidInternalKey(String key) {
        boolean isProd = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> Arrays.stream(PROD_PROFILES).anyMatch(prod -> prod.equalsIgnoreCase(p)));
        if (isProd) {
            if (internalKey == null || internalKey.isBlank()) return false;
            return key != null && !key.isBlank() && key.equals(internalKey);
        }
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
