package com.tomirapaccioni.botplatform.crm.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Valida X-Internal-Key para endpoints internos (resolve, link conversation).
 * En perfil prod: key obligatoria; en dev opcional si no está configurada.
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

    public boolean isValid(String providedKey) {
        boolean isProd = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> Arrays.stream(PROD_PROFILES).anyMatch(prod -> prod.equalsIgnoreCase(p)));
        if (isProd) {
            if (internalKey == null || internalKey.isBlank()) return false;
            return providedKey != null && !providedKey.isBlank() && providedKey.equals(internalKey);
        }
        if (internalKey == null || internalKey.isBlank()) return true;
        return providedKey != null && providedKey.equals(internalKey);
    }
}
