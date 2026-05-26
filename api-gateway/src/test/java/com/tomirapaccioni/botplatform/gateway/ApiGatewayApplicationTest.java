package com.tomirapaccioni.botplatform.gateway;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ApiGatewayApplication")
class ApiGatewayApplicationTest {

    @Test
    @DisplayName("arranca el contexto de Spring sin fallar")
    void contextLoads() {
        SpringApplication app = new SpringApplication(ApiGatewayApplication.class);
        app.setDefaultProperties(Map.of(
                "server.port", "0",
                "app.rate-limit.use-redis", "false",
                "app.jwt.secret", "testJwtSecretWithEnoughEntropyToBeValidForHs256ButOnlyForUnitTests"
        ));
        try (ConfigurableApplicationContext ctx = app.run()) {
            assertThat(ctx).isNotNull();
            assertThat(ctx.isActive()).isTrue();
        }
    }
}
