package com.tomirapaccioni.botplatform.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Añade cabeceras CORS a todas las respuestas del gateway cuando el request trae Origin permitido.
 * Así las respuestas exitosas (p. ej. 201 en /api/auth/register) no son bloqueadas por el navegador
 * y se evita "Http failure response ... 0 Unknown Error" en Angular.
 */
@Slf4j
@Component
public class CorsResponseHeadersGlobalFilter implements GlobalFilter, Ordered {

    private final String allowedOriginsCommaSeparated;

    public CorsResponseHeadersGlobalFilter(
            @Value("${CORS_ALLOWED_ORIGINS:http://localhost:4200,http://localhost:3000,http://localhost:5173,http://127.0.0.1:4200}") String allowedOriginsCommaSeparated) {
        this.allowedOriginsCommaSeparated = allowedOriginsCommaSeparated != null ? allowedOriginsCommaSeparated : "";
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!StringUtils.hasText(allowedOriginsCommaSeparated)) {
            return chain.filter(exchange);
        }
        String origin = exchange.getRequest().getHeaders().getFirst("Origin");
        if (!StringUtils.hasText(origin)) {
            return chain.filter(exchange);
        }
        Set<String> allowed = Arrays.stream(allowedOriginsCommaSeparated.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toSet());
        if (!allowed.contains(origin)) {
            return chain.filter(exchange);
        }
        ServerHttpResponse response = exchange.getResponse();
        // beforeCommit: anade CORS justo antes de enviar la respuesta (despues de que el backend responda).
        // Usar set() en lugar de add() para evitar duplicados (identity-service tambien anade CORS).
        response.beforeCommit(() -> {
            response.getHeaders().set("Access-Control-Allow-Origin", origin);
            response.getHeaders().set("Access-Control-Allow-Credentials", "true");
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
