package com.tomirapaccioni.botplatform.gateway.config;

import com.tomirapaccioni.botplatform.gateway.ApiGatewayApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.reactive.function.client.WebClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = ApiGatewayApplication.class, properties = {
        "app.rate-limit.use-redis=false",
        "app.internal-key=test",
        "app.jwt.secret=testJwtSecretWithEnoughEntropyToBeValidForHs256ButOnlyForUnitTests"
})
@DisplayName("WebClientConfig")
class WebClientConfigTest {

    @Autowired(required = false)
    private WebClient webClient;

    @Test
    @DisplayName("registra bean WebClient en el contexto")
    void webClientBeanIsPresent() {
        assertThat(webClient).isNotNull();
    }
}
