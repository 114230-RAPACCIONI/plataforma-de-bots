package com.tomirapaccioni.botplatform.gateway.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Carga RateLimitRedisConfig cuando app.rate-limit.use-redis=true.
 * Los beans se crean; la conexión real a Redis es lazy (puede fallar después si Redis no está).
 */
@SpringBootTest(classes = RateLimitRedisConfigTest.TestConfig.class)
@TestPropertySource(properties = {
        "app.rate-limit.use-redis=true",
        "spring.data.redis.host=localhost",
        "spring.data.redis.port=6379"
})
@DisplayName("RateLimitRedisConfig")
class RateLimitRedisConfigTest {

    @Import(RateLimitRedisConfig.class)
    static class TestConfig {
    }

    @Autowired(required = false)
    private ReactiveRedisConnectionFactory reactiveRedisConnectionFactory;

    @Autowired(required = false)
    private ReactiveStringRedisTemplate reactiveStringRedisTemplate;

    @Test
    @DisplayName("registra ReactiveRedisConnectionFactory cuando use-redis=true")
    void reactiveRedisConnectionFactoryBeanIsPresent() {
        assertThat(reactiveRedisConnectionFactory).isNotNull();
    }

    @Test
    @DisplayName("registra ReactiveStringRedisTemplate cuando use-redis=true")
    void reactiveStringRedisTemplateBeanIsPresent() {
        assertThat(reactiveStringRedisTemplate).isNotNull();
    }
}
