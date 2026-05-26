package com.tomirapaccioni.botplatform.gateway.filter;

import com.tomirapaccioni.botplatform.gateway.ratelimit.RedisRateLimitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.net.InetSocketAddress;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RateLimitingGlobalFilter")
class RateLimitingGlobalFilterTest {

    private static final String PATH_LOGIN = "/api/v1/auth/login";
    private static final String PATH_REGISTER = "/api/v1/auth/register";
    private static final String PATH_BOT_MESSAGE = "/api/v1/bot/message";
    private static final String PATH_OTHER = "/api/other";

    @Mock
    private GatewayFilterChain chain;

    private RateLimitingGlobalFilter filter;
    private final AtomicBoolean chainCalled = new AtomicBoolean(false);

    @BeforeEach
    void setUp() {
        filter = new RateLimitingGlobalFilter(2, 3, "http://localhost:4200");
        lenient().when(chain.filter(any(ServerWebExchange.class))).thenAnswer(inv -> {
            chainCalled.set(true);
            return Mono.empty();
        });
    }

    private ServerWebExchange exchange(String path) {
        return MockServerWebExchange.from(MockServerHttpRequest.get(path));
    }

    @Nested
    @DisplayName("resolveKey")
    class ResolveKey {

        @Test
        @DisplayName("para /api/bot/message con X-API-Key usa apikey:prefix")
        void botMessageWithApiKey_usesApiKeyPrefix() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_BOT_MESSAGE).header("X-API-Key", "mykey123456789012345").build());

            String key = filter.resolveKey(ex.getRequest(), PATH_BOT_MESSAGE);

            // Código usa prefijo de la API Key (Math.min(16, length)) para la clave de rate limit
            assertThat(key).startsWith("apikey:mykey").matches("^apikey:.{12,17}$");
        }

        @Test
        @DisplayName("para /api/bot/message con API Key corta usa toda la clave")
        void botMessageWithShortApiKey() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_BOT_MESSAGE).header("X-API-Key", "short").build());

            String key = filter.resolveKey(ex.getRequest(), PATH_BOT_MESSAGE);

            assertThat(key).isEqualTo("apikey:short");
        }

        @Test
        @DisplayName("usa X-Forwarded-For cuando está presente")
        void usesForwardedFor() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.get(PATH_LOGIN).header("X-Forwarded-For", "192.168.1.1").build());

            String key = filter.resolveKey(ex.getRequest(), PATH_LOGIN);

            assertThat(key).isEqualTo("ip:192.168.1.1");
        }

        @Test
        @DisplayName("toma la primera IP de X-Forwarded-For con varias")
        void firstIpFromForwardedFor() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.get(PATH_LOGIN).header("X-Forwarded-For", "10.0.0.1, 10.0.0.2").build());

            String key = filter.resolveKey(ex.getRequest(), PATH_LOGIN);

            assertThat(key).isEqualTo("ip:10.0.0.1");
        }

        @Test
        @DisplayName("usa remote address cuando no hay X-Forwarded-For")
        void usesRemoteAddress() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.get(PATH_LOGIN).remoteAddress(new InetSocketAddress("127.0.0.1", 12345)).build());

            String key = filter.resolveKey(ex.getRequest(), PATH_LOGIN);

            assertThat(key).isEqualTo("ip:127.0.0.1");
        }

        @Test
        @DisplayName("devuelve ip:unknown cuando no hay remote ni forwarded")
        void returnsUnknownWhenNoAddress() {
            ServerWebExchange ex = MockServerWebExchange.from(MockServerHttpRequest.get(PATH_LOGIN));

            String key = filter.resolveKey(ex.getRequest(), PATH_LOGIN);

            assertThat(key).isEqualTo("ip:unknown");
        }
    }

    @Nested
    @DisplayName("allowRequestInMemory")
    class AllowRequestInMemory {

        @Test
        @DisplayName("permite cuando bajo el límite")
        void allowsWhenUnderLimit() {
            ConcurrentHashMap<String, Deque<java.time.Instant>> buckets = new ConcurrentHashMap<>();
            assertThat(filter.allowRequestInMemory("key1", buckets, 2)).isTrue();
            assertThat(filter.allowRequestInMemory("key1", buckets, 2)).isTrue();
        }

        @Test
        @DisplayName("deniega cuando se supera el límite")
        void deniesWhenOverLimit() {
            ConcurrentHashMap<String, Deque<java.time.Instant>> buckets = new ConcurrentHashMap<>();
            filter.allowRequestInMemory("key2", buckets, 2);
            filter.allowRequestInMemory("key2", buckets, 2);
            assertThat(filter.allowRequestInMemory("key2", buckets, 2)).isFalse();
        }
    }

    @Nested
    @DisplayName("maskKey")
    class MaskKey {

        @Test
        @DisplayName("enmascara clave larga")
        void masksLongKey() {
            assertThat(RateLimitingGlobalFilter.maskKey("apikey:123456789")).isEqualTo("apikey***");
        }

        @Test
        @DisplayName("devuelve *** para null")
        void nullReturnsStars() {
            assertThat(RateLimitingGlobalFilter.maskKey(null)).isEqualTo("***");
        }

        @Test
        @DisplayName("devuelve *** para clave corta")
        void shortKeyReturnsStars() {
            assertThat(RateLimitingGlobalFilter.maskKey("abc")).isEqualTo("***");
        }
    }

    @Nested
    @DisplayName("filter")
    class Filter {

        @Test
        @DisplayName("rutas no limitadas pasan al chain")
        void nonLimitedPath_continuesChain() {
            ServerWebExchange ex = exchange(PATH_OTHER);

            Mono<Void> result = filter.filter(ex, chain);

            StepVerifier.create(result).verifyComplete();
            assertThat(chainCalled.get()).isTrue();
        }

        @Test
        @DisplayName("login dentro del límite continúa")
        void loginWithinLimit_continues() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_LOGIN).remoteAddress(new InetSocketAddress("1.2.3.4", 80)).build());

            filter.filter(ex, chain).block();
            filter.filter(ex, chain).block();

            assertThat(chainCalled.get()).isTrue();
        }

        @Test
        @DisplayName("login por encima del límite devuelve 429")
        void loginOverLimit_returns429() {
            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_LOGIN).remoteAddress(new InetSocketAddress("10.10.10.10", 80)).build());

            for (int i = 0; i < 2; i++) {
                filter.filter(ex, chain).block();
            }
            chainCalled.set(false);
            filter.filter(ex, chain).block();

            assertThat(chainCalled.get()).isFalse();
            assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        }

        @Test
        @DisplayName("con Redis inyectado usa Redis y continúa si allow")
        void withRedis_allowsWhenRedisAllows() {
            RedisRateLimitService redis = org.mockito.Mockito.mock(RedisRateLimitService.class);
            when(redis.allowRequest(any(), any(Integer.class))).thenReturn(Mono.just(true));
            ReflectionTestUtils.setField(filter, "redisRateLimitService", redis);

            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_LOGIN).remoteAddress(new InetSocketAddress("5.6.7.8", 80)).build());

            filter.filter(ex, chain).block();

            assertThat(chainCalled.get()).isTrue();
            verify(redis).allowRequest(org.mockito.ArgumentMatchers.eq("req:login/register:ip:5.6.7.8"), org.mockito.ArgumentMatchers.eq(2));
        }

        @Test
        @DisplayName("con Redis que deniega devuelve 429")
        void withRedis_deniesWhenRedisDenies() {
            RedisRateLimitService redis = org.mockito.Mockito.mock(RedisRateLimitService.class);
            when(redis.allowRequest(any(), any(Integer.class))).thenReturn(Mono.just(false));
            ReflectionTestUtils.setField(filter, "redisRateLimitService", redis);

            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_LOGIN).remoteAddress(new InetSocketAddress("5.6.7.8", 80)).build());

            filter.filter(ex, chain).block();

            assertThat(chainCalled.get()).isFalse();
            assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        }

        @Test
        @DisplayName("cuando Redis falla hace fallback a in-memory y continúa si permite")
        void whenRedisFails_fallbackToInMemory() {
            RedisRateLimitService redis = org.mockito.Mockito.mock(RedisRateLimitService.class);
            lenient().when(redis.allowRequest(any(), any(Integer.class))).thenReturn(Mono.error(new RuntimeException("Redis down")));
            ReflectionTestUtils.setField(filter, "redisRateLimitService", redis);

            ServerWebExchange ex = MockServerWebExchange.from(
                    MockServerHttpRequest.post(PATH_LOGIN).remoteAddress(new InetSocketAddress("9.9.9.9", 80)).build());

            filter.filter(ex, chain).block();

            assertThat(chainCalled.get()).isTrue();
        }
    }
}
