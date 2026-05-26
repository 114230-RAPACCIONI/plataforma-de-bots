package com.tomirapaccioni.botplatform.identity.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Valida el header X-Internal-Key para endpoints internos (llamadas desde otros microservicios).
 */
@Component
public class InternalKeyValidator {

    private static final String[] PROD_PROFILES = {"prod", "production"};

    private final Environment environment;

    @Value("${app.internal.key:}")
    private String internalKey;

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
