package com.tomirapaccioni.botplatform.gateway.util;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Utilidades para construir respuestas HTTP de error desde filtros del gateway.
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
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"" + errorCode + "\",\"message\":\"" + escapeJson(message) + "\"}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
