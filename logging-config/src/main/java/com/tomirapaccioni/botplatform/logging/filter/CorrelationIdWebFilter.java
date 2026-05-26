package com.tomirapaccioni.botplatform.logging.filter;

import com.tomirapaccioni.botplatform.logging.LoggingConstants;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * Filtro reactivo (API Gateway): propaga o genera correlation-id y trace-id,
 * los añade a la respuesta y a la petición mutada para que los backends los reciban.
 * Registrado vía LoggingReactiveAutoConfiguration. En entornos reactivos el MDC no se propaga;
 * para logs con correlation-id en Gateway usar Micrometer Tracing o loguear desde exchange.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdWebFilter implements WebFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String correlationId = request.getHeaders().getFirst(LoggingConstants.HEADER_CORRELATION_ID);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        String traceId = request.getHeaders().getFirst(LoggingConstants.HEADER_TRACE_ID);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }
        String cid = correlationId;
        String tid = traceId;
        exchange.getResponse().getHeaders().add(LoggingConstants.HEADER_CORRELATION_ID, cid);
        exchange.getResponse().getHeaders().add(LoggingConstants.HEADER_TRACE_ID, tid);
        ServerHttpRequest newRequest = request.mutate()
                .header(LoggingConstants.HEADER_CORRELATION_ID, cid)
                .header(LoggingConstants.HEADER_TRACE_ID, tid)
                .build();
        ServerWebExchange mutated = exchange.mutate().request(newRequest).build();
        return chain.filter(mutated);
    }
}
