package com.tomirapaccioni.botplatform.payment.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.Arrays;

/**
 * En perfil prod exige MERCADOPAGO_ACCESS_TOKEN configurado; si falta, falla el arranque.
 */
@Configuration
public class ProductionSecretsValidationConfig {

    private static final String[] PROD_PROFILES = {"prod", "production"};

    @Bean
    public ApplicationRunner mercadoPagoTokenValidationRunner(Environment env, MercadoPagoProperties mercadoPagoProperties) {
        return args -> {
            boolean isProd = Arrays.stream(env.getActiveProfiles())
                    .anyMatch(p -> Arrays.stream(PROD_PROFILES).anyMatch(prod -> prod.equalsIgnoreCase(p)));
            if (!isProd) return;
            String token = mercadoPagoProperties.getAccessToken();
            if (token == null || token.isBlank()) {
                throw new IllegalStateException(
                        "En producción MERCADOPAGO_ACCESS_TOKEN debe estar definido. Configure la variable de entorno MERCADOPAGO_ACCESS_TOKEN.");
            }
        };
    }
}
