package com.tomirapaccioni.botplatform.gateway.ratelimit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Rate limit usando Redis (ventana fija 60 s).
 * Clave por tipo de ruta + identidad (ip, user_id, api_key).
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(ReactiveStringRedisTemplate.class)
public class RedisRateLimitService {

    private static final String KEY_PREFIX = "ratelimit:";
    private static final long WINDOW_SECONDS = 60;

    private final ReactiveStringRedisTemplate redisTemplate;

    /**
     * Comprueba si la petición está permitida. Incrementa contador en Redis.
     * @param key clave (ej. "login:ip:1.2.3.4", "bot:user:123", "bot:apikey:abc")
     * @param limit límite máximo en la ventana
     * @return Mono&lt;true&gt; si se permite, Mono&lt;false&gt; si se supera el límite
     */
    public Mono<Boolean> allowRequest(String key, int limit) {
        if (limit <= 0) return Mono.just(true);
        String redisKey = KEY_PREFIX + key;
        return redisTemplate.opsForValue().increment(redisKey)
                .flatMap(count -> {
                    if (count == 1) {
                        return redisTemplate.expire(redisKey, Duration.ofSeconds(WINDOW_SECONDS))
                                .thenReturn(count);
                    }
                    return Mono.just(count);
                })
                .map(count -> count <= limit)
                .doOnNext(allowed -> {
                    if (!allowed) {
                        log.debug("Rate limit exceeded: key={}", key);
                    }
                });
    }
}
