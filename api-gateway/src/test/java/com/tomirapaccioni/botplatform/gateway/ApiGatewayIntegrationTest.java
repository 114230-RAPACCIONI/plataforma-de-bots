package com.tomirapaccioni.botplatform.gateway;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "app.rate-limit.use-redis=false",
        "app.internal-key=test-internal",
        "app.jwt.secret=testJwtSecretWithEnoughEntropyToBeValidForHs256ButOnlyForUnitTests"
})
@AutoConfigureWebTestClient
@DisplayName("API Gateway integración")
class ApiGatewayIntegrationTest {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    @DisplayName("actuator health responde OK")
    void actuatorHealth_respondsOk() {
        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("ruta no definida devuelve 404")
    void unknownRoute_returns404() {
        webTestClient.get().uri("/api/unknown/path")
                .exchange()
                .expectStatus().isNotFound();
    }

    @Test
    @DisplayName("OPTIONS preflight a /api/auth/register devuelve 204 con headers CORS")
    void corsPreflight_returns204WithCorsHeaders() {
        webTestClient.options().uri("/api/auth/register")
                .header("Origin", "http://localhost:4200")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "Content-Type")
                .exchange()
                .expectStatus().isNoContent()
                .expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:4200")
                .expectHeader().valueEquals("Access-Control-Allow-Credentials", "true")
                .expectHeader().exists("Access-Control-Allow-Methods")
                .expectHeader().exists("Access-Control-Allow-Headers");
    }
}
