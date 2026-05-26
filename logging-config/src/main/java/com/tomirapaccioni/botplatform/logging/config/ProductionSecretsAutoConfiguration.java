package com.tomirapaccioni.botplatform.logging.config;

import com.tomirapaccioni.botplatform.logging.ProductionSecretsValidator;

import java.util.Arrays;
import java.util.Set;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

/**
 * Cuando el perfil activo es {@code prod} o {@code production}, falla el arranque si
 * algun secreto critico (JWT_SECRET, INTERNAL_KEY, MAIL_PASSWORD, MERCADOPAGO_WEBHOOK_SECRET)
 * no esta definido o usa un valor por defecto conocido.
 *
 * Servicios que no usan JWT (gateway, notification, bot-runtime) deben setear
 * {@code app.production.require-jwt=false} en su application.properties.
 * Los chequeos de mail/MP se activan unicamente si el servicio declara esas propiedades.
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
            if (profiles == null
                    || !Arrays.stream(profiles).map(String::toLowerCase)
                              .anyMatch(PRODUCTION_PROFILES::contains)) {
                return;
            }

            boolean requireJwt = env.getProperty("app.production.require-jwt", Boolean.class, true);
            boolean requireInternalKey = env.getProperty("app.production.require-internal-key", Boolean.class, true);

            String jwtSecret = firstNonEmpty(
                env.getProperty("jwt.secret", ""),
                env.getProperty("app.jwt.secret", "")
            );
            String internalKey = firstNonEmpty(
                env.getProperty("app.internal.key", ""),
                env.getProperty("app.internal-key", ""),
                env.getProperty("app.notification.internal-key", "")
            );

            if (requireJwt) {
                ProductionSecretsValidator.validateJwtSecret(jwtSecret);
            }
            if (requireInternalKey) {
                ProductionSecretsValidator.validateInternalKey(internalKey);
            }

            String emailMode = env.getProperty("notification.email.mode", "");
            if (!emailMode.isBlank()) {
                ProductionSecretsValidator.validateMailSecrets(
                    profiles,
                    emailMode,
                    env.getProperty("spring.mail.username", ""),
                    env.getProperty("spring.mail.password", "")
                );
            }

            String mpAccessToken = env.getProperty("mercadopago.access-token", "");
            if (!mpAccessToken.isBlank()) {
                Boolean requireMpSecret = env.getProperty(
                    "mercadopago.require-webhook-secret", Boolean.class, null);
                if (requireMpSecret == null) {
                    requireMpSecret = env.getProperty(
                        "app.production.require-webhook-secret", Boolean.class, true);
                }
                ProductionSecretsValidator.validateMercadoPagoSecrets(
                    profiles,
                    mpAccessToken,
                    env.getProperty("mercadopago.webhook-secret", ""),
                    requireMpSecret
                );
            }
        };
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (StringUtils.hasText(v)) return v;
        }
        return "";
    }
}
