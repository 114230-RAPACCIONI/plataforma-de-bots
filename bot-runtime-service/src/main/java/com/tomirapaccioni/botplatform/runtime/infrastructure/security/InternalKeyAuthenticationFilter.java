package com.tomirapaccioni.botplatform.runtime.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Arrays;

/**
 * Acepta llamadas con X-Internal-Key + X-User-Id (enviados por el gateway).
 * En producción: key obligatoria para /api/bot/message y /api/internal/*.
 * En dev: key opcional si no está configurada.
 */
@Component
public class InternalKeyAuthenticationFilter extends OncePerRequestFilter {

    private static final String[] PROD_PROFILES = {"prod", "production"};

    @Value("${app.internal.key:}")
    private String internalKey;

    private final Environment environment;

    public InternalKeyAuthenticationFilter(Environment environment) {
        this.environment = environment;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String key = request.getHeader("X-Internal-Key");
            String userIdHeader = request.getHeader("X-User-Id");
            boolean isBotMessagePath = request.getRequestURI() != null && request.getRequestURI().contains("/api/bot/message");
            boolean isInternalPath = request.getRequestURI() != null && request.getRequestURI().startsWith("/api/internal/");
            boolean isProd = Arrays.stream(environment.getActiveProfiles())
                    .anyMatch(p -> Arrays.stream(PROD_PROFILES).anyMatch(prod -> prod.equalsIgnoreCase(p)));

            if (isBotMessagePath || isInternalPath) {
                if (isProd && (internalKey == null || internalKey.isBlank())) {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid X-Internal-Key\"}");
                    return;
                }
                if (StringUtils.hasText(internalKey) && (key == null || !key.equals(internalKey))) {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid X-Internal-Key\"}");
                    return;
                }
            }
            if (internalKey == null || internalKey.isBlank() || (key != null && key.equals(internalKey))) {
                if (userIdHeader != null && !userIdHeader.isBlank()) {
                    try {
                        Long userId = Long.parseLong(userIdHeader.trim());
                        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                                userId, null, Collections.emptyList());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } catch (NumberFormatException ignored) {}
                } else if (request.getRequestURI() != null && request.getRequestURI().contains("/process-channel-message")) {
                    // channel-service: userId viene en el body; el controller lo establecerá
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            -1L, null, Collections.emptyList());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
