package com.tomirapaccioni.botplatform.gateway.util;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Utilidades para construir respuestas HTTP de error desde filtros del gateway.
 * Las respuestas de error incluyen CORS para que el navegador no las bloquee (evita "0 Unknown Error" en Angular).
 */
public final class GatewayResponseUtils {

    private GatewayResponseUtils() {
    }

    /**
     * Escapa una cadena para incluirla de forma segura en un valor JSON (entre comillas).
     */
    public static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /**
     * Escribe una respuesta JSON de error con el status y cuerpo {"error":"...","message":"..."} y devuelve Mono&lt;Void&gt;.
     */
    public static Mono<Void> writeJsonError(ServerWebExchange exchange, HttpStatus status, String errorCode, String message) {
        return writeJsonErrorWithCors(exchange, status, errorCode, message, null);
    }

    /**
     * Igual que writeJsonError pero añade cabeceras CORS si el Origin está en allowedOrigins (lista separada por comas).
     * Evita que el navegador bloquee la respuesta y muestre "0 Unknown Error".
     */
    public static Mono<Void> writeJsonErrorWithCors(ServerWebExchange exchange, HttpStatus status, String errorCode, String message, String allowedOriginsCommaSeparated) {
        if (StringUtils.hasText(allowedOriginsCommaSeparated)) {
            String origin = exchange.getRequest().getHeaders().getFirst("Origin");
            if (StringUtils.hasText(origin)) {
                Set<String> allowed = Arrays.stream(allowedOriginsCommaSeparated.split(","))
                        .map(String::trim)
                        .filter(StringUtils::hasText)
                        .collect(Collectors.toSet());
                if (allowed.contains(origin)) {
                    exchange.getResponse().getHeaders().add("Access-Control-Allow-Origin", origin);
                    exchange.getResponse().getHeaders().add("Access-Control-Allow-Credentials", "true");
                }
            }
        }
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"" + errorCode + "\",\"message\":\"" + escapeJson(message) + "\"}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
