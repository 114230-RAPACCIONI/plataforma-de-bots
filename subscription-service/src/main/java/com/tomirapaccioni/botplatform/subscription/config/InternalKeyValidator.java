package com.tomirapaccioni.botplatform.subscription.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Valida X-Internal-Key para endpoints internos (on-payment-approved, create-initial, etc.).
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
