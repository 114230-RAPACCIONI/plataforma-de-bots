package com.tomirapaccioni.botplatform.audit.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Validador de la clave interna X-Internal-Key para endpoints internos.
 * En perfil prod: key obligatoria (configurada y enviada); si falta → 401.
 * En dev: si app.internal.key está vacío, cualquier clave es válida.
 */
@Component
public class InternalKeyValidator {

    private static final String[] PROD_PROFILES = {"prod", "production"};

    @Value("${app.internal.key:}")
    private String internalKey;

    private final Environment environment;

    public InternalKeyValidator(Environment environment) {
        this.environment = environment;
    }

    /**
     * Valida si la clave proporcionada es correcta.
     * En producción exige key configurada y enviada; en dev key opcional si no está configurada.
     */
    public boolean isValid(String key) {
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
