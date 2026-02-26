package com.tomirapaccioni.botplatform.logging;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Valida que en perfil de producción JWT_SECRET e INTERNAL_KEY estén definidos
 * y no sean los valores por defecto de desarrollo. Falla el arranque si no se cumple.
 */
public final class ProductionSecretsValidator {

    /** Valor por defecto de JWT en application.properties; no permitido en producción. */
    public static final String DEFAULT_JWT_SECRET = "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";

    private static final Set<String> PRODUCTION_PROFILES = Set.of("prod", "production");

    private ProductionSecretsValidator() {}

    /**
     * Comprueba que los secretos requeridos estén definidos y no sean default cuando el perfil es de producción.
     * @param activeProfiles perfiles activos (ej. Spring env.getActiveProfiles())
     * @param requireJwt si este servicio valida JWT y debe exigir JWT_SECRET en prod
     * @param jwtSecret valor inyectado de jwt.secret
     * @param requireInternalKey si este servicio usa X-Internal-Key y debe exigir INTERNAL_KEY en prod
     * @param internalKey valor inyectado de app.internal-key o app.internal.key
     * @throws IllegalStateException si estamos en prod y algún secreto requerido falta o es default
     */
    public static void validateProductionSecrets(
            String[] activeProfiles,
            boolean requireJwt,
            String jwtSecret,
            boolean requireInternalKey,
            String internalKey) {
        if (activeProfiles == null) return;
        Set<String> profiles = Arrays.stream(activeProfiles).map(String::toLowerCase).collect(Collectors.toSet());
        if (!profiles.stream().anyMatch(PRODUCTION_PROFILES::contains)) return;

        if (requireJwt) {
            if (jwtSecret == null || jwtSecret.isBlank()) {
                throw new IllegalStateException(
                    "En producción JWT_SECRET debe estar definido. Configure la variable de entorno JWT_SECRET.");
            }
            if (DEFAULT_JWT_SECRET.equals(jwtSecret.trim())) {
                throw new IllegalStateException(
                    "En producción no puede usarse el JWT_SECRET por defecto. Configure una variable de entorno JWT_SECRET segura.");
            }
        }
        if (requireInternalKey) {
            if (internalKey == null || internalKey.isBlank()) {
                throw new IllegalStateException(
                    "En producción INTERNAL_KEY debe estar definido. Configure la variable de entorno INTERNAL_KEY.");
            }
        }
    }
}
