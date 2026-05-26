package com.tomirapaccioni.botplatform.logging;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Valida que en perfil de produccion los secretos criticos (JWT_SECRET, INTERNAL_KEY,
 * MAIL_PASSWORD, MERCADOPAGO_WEBHOOK_SECRET, etc.) esten definidos y no sean valores
 * conocidos de desarrollo. Falla el arranque del contexto si no se cumple.
 *
 * Esta clase es el ultimo eslabon de defensa: aunque docker-compose ya exige las
 * variables via `:?`, este validador protege contra ejecuciones manuales (kubectl,
 * helm, mvn spring-boot:run -Dspring.profiles.active=prod) que se salten el compose.
 */
public final class ProductionSecretsValidator {

    /** Valores por defecto conocidos de JWT en application.properties; NO permitidos en produccion. */
    public static final Set<String> KNOWN_JWT_DEFAULTS = Set.of(
        "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong",
        "devJwtSecretKeyAtLeast256BitsLongForLocalDevelopment",
        "devJwtSecretKeyAtLeast256BitsLongForLocalDocker",
        "test-secret-key-for-jwt-token-generation-at-least-256-bits",
        "testSecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong"
    );

    /** Valor por defecto historico de JWT (mantenido para compatibilidad con codigo existente). */
    public static final String DEFAULT_JWT_SECRET =
        "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";

    /** Valores por defecto conocidos de INTERNAL_KEY; NO permitidos en produccion. */
    public static final Set<String> KNOWN_INTERNAL_KEY_DEFAULTS = Set.of(
        "dev-internal-key",
        "test-internal-key"
    );

    /** Longitud minima del JWT_SECRET en produccion (256 bits = 32 caracteres). */
    public static final int MIN_JWT_SECRET_LENGTH = 32;

    /** Longitud minima del INTERNAL_KEY en produccion. */
    public static final int MIN_INTERNAL_KEY_LENGTH = 24;

    private static final Set<String> PRODUCTION_PROFILES = Set.of("prod", "production");

    private ProductionSecretsValidator() {}

    private static boolean isProductionProfile(String[] activeProfiles) {
        if (activeProfiles == null) return false;
        Set<String> profiles = Arrays.stream(activeProfiles)
            .filter(p -> p != null)
            .map(String::toLowerCase)
            .collect(Collectors.toSet());
        return profiles.stream().anyMatch(PRODUCTION_PROFILES::contains);
    }

    /**
     * Variante legacy: solo valida JWT e INTERNAL_KEY (compatibilidad con codigo existente).
     */
    public static void validateProductionSecrets(
            String[] activeProfiles,
            boolean requireJwt,
            String jwtSecret,
            boolean requireInternalKey,
            String internalKey) {
        if (!isProductionProfile(activeProfiles)) return;

        if (requireJwt) validateJwtSecret(jwtSecret);
        if (requireInternalKey) validateInternalKey(internalKey);
    }

    /** Valida que JWT_SECRET no sea blank, no sea un default conocido y tenga longitud suficiente. */
    public static void validateJwtSecret(String jwtSecret) {
        if (jwtSecret == null || jwtSecret.isBlank()) {
            throw new IllegalStateException(
                "En produccion JWT_SECRET debe estar definido. " +
                "Configure la variable de entorno JWT_SECRET (minimo 32 caracteres).");
        }
        String trimmed = jwtSecret.trim();
        if (KNOWN_JWT_DEFAULTS.contains(trimmed)) {
            throw new IllegalStateException(
                "En produccion no puede usarse un JWT_SECRET por defecto conocido. " +
                "Genere uno fuerte con: openssl rand -base64 48");
        }
        if (trimmed.length() < MIN_JWT_SECRET_LENGTH) {
            throw new IllegalStateException(
                "JWT_SECRET demasiado corto (minimo " + MIN_JWT_SECRET_LENGTH + " caracteres). " +
                "Genere uno fuerte con: openssl rand -base64 48");
        }
    }

    /** Valida que INTERNAL_KEY no sea blank, no sea un default conocido y tenga longitud suficiente. */
    public static void validateInternalKey(String internalKey) {
        if (internalKey == null || internalKey.isBlank()) {
            throw new IllegalStateException(
                "En produccion INTERNAL_KEY debe estar definido. " +
                "Configure la variable de entorno INTERNAL_KEY (minimo 24 caracteres).");
        }
        String trimmed = internalKey.trim();
        if (KNOWN_INTERNAL_KEY_DEFAULTS.contains(trimmed)) {
            throw new IllegalStateException(
                "En produccion no puede usarse un INTERNAL_KEY por defecto conocido. " +
                "Genere uno fuerte con: openssl rand -hex 32");
        }
        if (trimmed.length() < MIN_INTERNAL_KEY_LENGTH) {
            throw new IllegalStateException(
                "INTERNAL_KEY demasiado corto (minimo " + MIN_INTERNAL_KEY_LENGTH + " caracteres). " +
                "Genere uno fuerte con: openssl rand -hex 32");
        }
    }

    /**
     * Valida secretos SMTP cuando notification-service esta en modo smtp.
     * Solo aplica si activeProfiles incluye prod/production y emailMode == "smtp".
     */
    public static void validateMailSecrets(
            String[] activeProfiles,
            String emailMode,
            String mailUsername,
            String mailPassword) {
        if (!isProductionProfile(activeProfiles)) return;
        if (emailMode == null || !"smtp".equalsIgnoreCase(emailMode.trim())) return;
        if (mailUsername == null || mailUsername.isBlank()) {
            throw new IllegalStateException(
                "En produccion con EMAIL_MODE=smtp MAIL_USERNAME debe estar definido.");
        }
        if (mailPassword == null || mailPassword.isBlank()) {
            throw new IllegalStateException(
                "En produccion con EMAIL_MODE=smtp MAIL_PASSWORD debe estar definido. " +
                "Para Gmail: generar App Password con 2FA habilitado.");
        }
    }

    /**
     * Valida MercadoPago en produccion.
     * Si hay access token configurado, el webhook secret tambien debe estarlo.
     */
    public static void validateMercadoPagoSecrets(
            String[] activeProfiles,
            String accessToken,
            String webhookSecret,
            boolean requireWebhookSecret) {
        if (!isProductionProfile(activeProfiles)) return;
        boolean tokenPresent = accessToken != null && !accessToken.isBlank();
        if (tokenPresent && requireWebhookSecret
                && (webhookSecret == null || webhookSecret.isBlank())) {
            throw new IllegalStateException(
                "En produccion MERCADOPAGO_WEBHOOK_SECRET debe estar definido cuando " +
                "MERCADOPAGO_ACCESS_TOKEN esta configurado. " +
                "Configurarlo en el panel de MercadoPago y exportarlo como variable de entorno.");
        }
    }
}
