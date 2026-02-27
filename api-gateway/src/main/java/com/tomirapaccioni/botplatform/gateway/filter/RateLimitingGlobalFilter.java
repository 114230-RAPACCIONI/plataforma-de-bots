package com.tomirapaccioni.botplatform.gateway.filter;

import com.tomirapaccioni.botplatform.gateway.ratelimit.RedisRateLimitService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Rate limiting por ruta: login, register y /api/bot/message.
 * Clave: IP (login/register), o api_key / user_id / IP (bot/message).
 * Usa Redis cuando app.rate-limit.use-redis=true; si no, in-memory.
 * Llamadas internas (X-Internal-Key sin cliente) no se limitan por este filtro.
 */
@Slf4j
@Component
public class RateLimitingGlobalFilter implements GlobalFilter, Ordered {

    private static final long WINDOW_SECONDS = 60;
    private static final String PATH_LOGIN = "/api/auth/login";
    private static final String PATH_REGISTER = "/api/auth/register";
    private static final String PATH_BOT_MESSAGE = "/api/bot/message";

    private final int limitLoginRegister;
    private final int limitBotMessage;
    private final ConcurrentHashMap<String, Deque<Instant>> loginRegisterBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Instant>> botMessageBuckets = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private RedisRateLimitService redisRateLimitService;

    public RateLimitingGlobalFilter(
            @Value("${app.rate-limit.login-register:10}") int limitLoginRegister,
            @Value("${app.rate-limit.bot-message:120}") int limitBotMessage) {
        this.limitLoginRegister = Math.max(1, limitLoginRegister);
        this.limitBotMessage = Math.max(1, limitBotMessage);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        String key = resolveKey(exchange.getRequest(), path);

        if (PATH_LOGIN.equals(path) || PATH_REGISTER.equals(path)) {
            return checkAllow(key, limitLoginRegister, loginRegisterBuckets, "login/register",
                    "Demasiados intentos de login/registro. Intente más tarde.", exchange, chain);
        }
        if (PATH_BOT_MESSAGE.equals(path)) {
            return checkAllow(key, limitBotMessage, botMessageBuckets, "bot/message",
                    "Límite de mensajes excedido. Intente más tarde.", exchange, chain);
        }
        return chain.filter(exchange);
    }

    private Mono<Void> checkAllow(String key, int limit,
                                   ConcurrentHashMap<String, Deque<Instant>> buckets, String label,
                                   String message429, ServerWebExchange exchange, GatewayFilterChain chain) {
        if (redisRateLimitService != null) {
            return redisRateLimitService.allowRequest("req:" + label + ":" + key, limit)
                    .onErrorResume(e -> {
                        log.debug("Redis rate limit fallback to in-memory: {}", e.getMessage());
                        return Mono.just(allowRequestInMemory(key, buckets, limit));
                    })
                    .flatMap(allowed -> {
                        if (allowed) return chain.filter(exchange);
                        log.warn("Rate limit exceeded: {} key={}", label, maskKey(key));
                        return respondTooManyRequests(exchange, message429);
                    });
        }
        if (!allowRequestInMemory(key, buckets, limit)) {
            log.warn("Rate limit exceeded: {} key={}", label, maskKey(key));
            return respondTooManyRequests(exchange, message429);
        }
        return chain.filter(exchange);
    }

    private String resolveKey(ServerHttpRequest request, String path) {
        if (PATH_BOT_MESSAGE.equals(path)) {
            String apiKey = request.getHeaders().getFirst("X-API-Key");
            if (StringUtils.hasText(apiKey)) {
                return "apikey:" + apiKey.substring(0, Math.min(16, apiKey.length()));
            }
        }
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return "ip:" + forwarded.split(",")[0].trim();
        }
        if (request.getRemoteAddress() != null) {
            return "ip:" + request.getRemoteAddress().getAddress().getHostAddress();
        }
        return "ip:unknown";
    }

    private boolean allowRequestInMemory(String key, ConcurrentHashMap<String, Deque<Instant>> buckets, int limit) {
        Deque<Instant> deque = buckets.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        synchronized (deque) {
            Instant cutoff = Instant.now().minusSeconds(WINDOW_SECONDS);
            while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
                deque.pollFirst();
            }
            if (deque.size() >= limit) {
                return false;
            }
            deque.addLast(Instant.now());
            return true;
        }
    }

    private static String maskKey(String key) {
        if (key == null || key.length() < 8) return "***";
        return key.substring(0, 6) + "***";
    }

    private Mono<Void> respondTooManyRequests(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"" + escapeJson(message) + "\"}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
