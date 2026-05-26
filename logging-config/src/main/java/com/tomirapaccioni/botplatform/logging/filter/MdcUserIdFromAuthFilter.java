package com.tomirapaccioni.botplatform.logging.filter;

import com.tomirapaccioni.botplatform.logging.LoggingConstants;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Rellena userId en MDC desde el SecurityContext (autenticación JWT).
 * Corre después de la cadena de seguridad para que el principal esté disponible.
 * Si X-User-Id ya fue puesto por CorrelationIdFilter (p. ej. desde gateway con API Key), no sobrescribe.
 */
@Order(Ordered.LOWEST_PRECEDENCE)
public class MdcUserIdFromAuthFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        try {
            if (MDC.get(LoggingConstants.MDC_USER_ID) == null) {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() != null) {
                    Object principal = auth.getPrincipal();
                    if (principal instanceof Long userId) {
                        MDC.put(LoggingConstants.MDC_USER_ID, String.valueOf(userId));
                    }
                }
            }
        } catch (Exception ignored) {
            // No romper la cadena si falla el MDC
        }
        filterChain.doFilter(request, response);
    }
}
