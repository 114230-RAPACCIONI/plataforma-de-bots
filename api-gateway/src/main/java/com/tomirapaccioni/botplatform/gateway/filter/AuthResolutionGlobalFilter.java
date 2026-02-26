package com.tomirapaccioni.botplatform.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Añade X-Internal-Key a todas las peticiones hacia microservicios.
 * Si viene X-API-Key, valida contra api-key-service y añade X-User-Id y X-Bot-Id.
 */
@Slf4j
@Component
public class AuthResolutionGlobalFilter implements GlobalFilter, Ordered {

    private final WebClient webClient;
    private final String internalKey;
    private final String apiKeyServiceUrl;

    public AuthResolutionGlobalFilter(WebClient webClient,
                                      @Value("${app.internal-key:}") String internalKey,
                                      @Value("${app.api-key-service-url:http://localhost:8085}") String apiKeyServiceUrl) {
        this.webClient = webClient;
        this.internalKey = internalKey != null ? internalKey : "";
        this.apiKeyServiceUrl = apiKeyServiceUrl.trim().replaceAll("/$", "");
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        String apiKey = request.getHeaders().getFirst("X-API-Key");

        // 1) Resolver API Key si viene en el request (para /api/bot/message u otros)
        if (StringUtils.hasText(apiKey)) {
            return validateApiKeyAndContinue(apiKey, exchange, chain);
        }

        // 2) Solo añadir X-Internal-Key y continuar
        return chain.filter(mutateRequestWithInternalKey(exchange));
    }

    private Mono<Void> validateApiKeyAndContinue(String apiKey, ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!StringUtils.hasText(apiKeyServiceUrl)) {
            log.warn("X-API-Key present but api-key-service URL not configured");
            return chain.filter(mutateRequestWithInternalKey(exchange));
        }

        String url = apiKeyServiceUrl + "/api/internal/validate";
        return webClient.post()
                .uri(url)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .headers(h -> {
                    if (StringUtils.hasText(internalKey)) {
                        h.set("X-Internal-Key", internalKey);
                    }
                })
                .bodyValue(Map.of("apiKey", apiKey))
                .retrieve()
                .onStatus((HttpStatusCode status) -> status.is4xxClientError(), res -> Mono.error(new RuntimeException("Invalid API Key")))
                .onStatus((HttpStatusCode status) -> status.is5xxServerError(), res -> Mono.error(new RuntimeException("API Key service error")))
                .bodyToMono(Map.class)
                .timeout(java.time.Duration.ofSeconds(5))
                .flatMap(body -> {
                    Object userIdObj = body.get("userId");
                    Object botIdObj = body.get("botId");
                    final Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : null;
                    final String botId = botIdObj != null ? botIdObj.toString() : null;
                    ServerWebExchange mutated = exchange.mutate()
                            .request(r -> {
                                r.headers(h -> {
                                    if (StringUtils.hasText(internalKey)) {
                                        h.set("X-Internal-Key", internalKey);
                                    }
                                    if (userId != null) {
                                        h.set("X-User-Id", String.valueOf(userId));
                                    }
                                    if (StringUtils.hasText(botId)) {
                                        h.set("X-Bot-Id", botId);
                                    }
                                });
                            })
                            .build();
                    return chain.filter(mutated);
                })
                .onErrorResume(e -> {
                    log.debug("API Key validation failed: {}", e.getMessage());
                    return respondUnauthorized(exchange, "Invalid or expired API Key");
                });
    }

    private ServerWebExchange mutateRequestWithInternalKey(ServerWebExchange exchange) {
        if (!StringUtils.hasText(internalKey)) {
            return exchange;
        }
        return exchange.mutate()
                .request(r -> r.headers(h -> h.set("X-Internal-Key", internalKey)))
                .build();
    }

    private Mono<Void> respondUnauthorized(ServerWebExchange exchange, String message) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"UNAUTHORIZED\",\"message\":\"" + escapeJson(message) + "\"}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
