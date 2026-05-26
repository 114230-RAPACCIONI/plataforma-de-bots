package com.tomirapaccioni.botplatform.logging.filter;

import com.tomirapaccioni.botplatform.logging.LoggingConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Filtro servlet que propaga o genera correlation-id y trace-id y los pone en MDC
 * para que aparezcan en cada línea de log. También añade la cabecera de respuesta
 * para que el cliente pueda correlacionar.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        try {
            String correlationId = request.getHeader(LoggingConstants.HEADER_CORRELATION_ID);
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = UUID.randomUUID().toString();
            }
            String traceId = request.getHeader(LoggingConstants.HEADER_TRACE_ID);
            if (traceId == null || traceId.isBlank()) {
                traceId = UUID.randomUUID().toString();
            }
            MDC.put(LoggingConstants.MDC_CORRELATION_ID, correlationId);
            MDC.put(LoggingConstants.MDC_TRACE_ID, traceId);
            String userIdHeader = request.getHeader(LoggingConstants.HEADER_USER_ID);
            if (userIdHeader != null && !userIdHeader.isBlank()) {
                MDC.put(LoggingConstants.MDC_USER_ID, userIdHeader.trim());
            }
            String botIdHeader = request.getHeader(LoggingConstants.HEADER_BOT_ID);
            if (botIdHeader != null && !botIdHeader.isBlank()) {
                MDC.put(LoggingConstants.MDC_BOT_ID, botIdHeader.trim());
            }
            response.setHeader(LoggingConstants.HEADER_CORRELATION_ID, correlationId);
            response.setHeader(LoggingConstants.HEADER_TRACE_ID, traceId);
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(LoggingConstants.MDC_CORRELATION_ID);
            MDC.remove(LoggingConstants.MDC_TRACE_ID);
            MDC.remove(LoggingConstants.MDC_USER_ID);
            MDC.remove(LoggingConstants.MDC_BOT_ID);
        }
    }
}
