package com.tomirapaccioni.botplatform.logging.config;

import com.tomirapaccioni.botplatform.logging.ProductionSecretsValidator;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * Cuando el perfil activo es {@code prod} o {@code production}, falla el arranque si
 * JWT_SECRET o INTERNAL_KEY no están definidos o usan el valor por defecto de desarrollo.
 * Servicios que no usan JWT (gateway, notification, bot-runtime) deben setear
 * {@code app.production.require-jwt=false} en su application.properties.
 */
@AutoConfiguration
public class ProductionSecretsAutoConfiguration {

    private static final Set<String> PRODUCTION_PROFILES = Set.of("prod", "production");

    @Bean
    public ApplicationRunner productionSecretsValidationRunner(Environment env) {
        return args -> {
            String[] profiles = env.getActiveProfiles();
            if (profiles == null || profiles.length == 0) {
                String defaultProfile = env.getProperty("spring.profiles.default", "");
                if (!defaultProfile.isBlank()) profiles = new String[] { defaultProfile };
            }
            if (profiles == null || !Arrays.stream(profiles).map(String::toLowerCase).anyMatch(PRODUCTION_PROFILES::contains)) {
                return;
            }
            boolean requireJwt = env.getProperty("app.production.require-jwt", Boolean.class, true);
            String jwtSecret = env.getProperty("jwt.secret", "");
            String internalKey = firstNonEmpty(
                env.getProperty("app.internal.key", ""),
                env.getProperty("app.internal-key", ""),
                env.getProperty("app.notification.internal-key", "")
            );
            ProductionSecretsValidator.validateProductionSecrets(
                profiles, requireJwt, jwtSecret, true, internalKey);
        };
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (StringUtils.hasText(v)) return v;
        }
        return "";
    }
}
