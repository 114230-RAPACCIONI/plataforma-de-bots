package com.tomirapaccioni.botplatform.runtime.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/**
 * Acepta llamadas con X-Internal-Key + X-User-Id (enviados por el gateway/monolito)
 * y establece el userId como principal para el orquestador.
 */
@Component
public class InternalKeyAuthenticationFilter extends OncePerRequestFilter {

    @Value("${app.internal.key:}")
    private String internalKey;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String key = request.getHeader("X-Internal-Key");
            String userIdHeader = request.getHeader("X-User-Id");
            boolean isBotMessagePath = request.getRequestURI() != null && request.getRequestURI().contains("/api/bot/message");
            boolean isInternalPath = request.getRequestURI() != null && request.getRequestURI().startsWith("/api/internal/");
            if (StringUtils.hasText(internalKey) && (isBotMessagePath || isInternalPath) && (key == null || !key.equals(internalKey))) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid X-Internal-Key\"}");
                return;
            }
            if (key != null && userIdHeader != null && !userIdHeader.isBlank()) {
                if (internalKey == null || internalKey.isBlank() || key.equals(internalKey)) {
                    try {
                        Long userId = Long.parseLong(userIdHeader.trim());
                        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                userId, null, Collections.emptyList());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
