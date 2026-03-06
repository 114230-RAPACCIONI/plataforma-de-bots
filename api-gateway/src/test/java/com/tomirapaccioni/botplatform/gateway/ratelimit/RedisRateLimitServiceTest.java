package com.tomirapaccioni.botplatform.gateway.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RedisRateLimitService")
class RedisRateLimitServiceTest {

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    @Mock
    private ReactiveValueOperations<String, String> valueOps;

    private RedisRateLimitService service;

    @BeforeEach
    void setUp() {
        service = new RedisRateLimitService(redisTemplate);
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    @Test
    @DisplayName("allowRequest con limit <= 0 permite siempre")
    void whenLimitZeroOrNegative_allowsRequest() {
        StepVerifier.create(service.allowRequest("key1", 0))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(service.allowRequest("key2", -1))
                .expectNext(true)
                .verifyComplete();
        verify(redisTemplate, never()).opsForValue();
    }

    @Test
    @DisplayName("allowRequest cuando count <= limit devuelve true")
    void whenCountWithinLimit_returnsTrue() {
        when(valueOps.increment(anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));

        StepVerifier.create(service.allowRequest("login:ip:1.2.3.4", 10))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    @DisplayName("allowRequest cuando count > limit devuelve false")
    void whenCountExceedsLimit_returnsFalse() {
        when(valueOps.increment(anyString())).thenReturn(Mono.just(11L));

        StepVerifier.create(service.allowRequest("req:login:ip:1.2.3.4", 10))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    @DisplayName("allowRequest usa prefijo ratelimit: en la clave")
    void usesKeyPrefix() {
        when(valueOps.increment(anyString())).thenReturn(Mono.just(1L));
        when(redisTemplate.expire(anyString(), any())).thenReturn(Mono.just(true));

        service.allowRequest("req:bot:user:123", 100).block();

        verify(valueOps).increment(eq("ratelimit:req:bot:user:123"));
    }
}
