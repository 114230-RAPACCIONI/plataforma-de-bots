package com.tomirapaccioni.botplatform.notification.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

/**
 * Valida X-Internal-Key para llamadas desde otros microservicios.
 * En producción (app.notification.internal-key configurada) rechaza si la key no coincide.
 */
public class InternalKeyAuthenticationFilter extends OncePerRequestFilter {

    private final String expectedKey;

    public InternalKeyAuthenticationFilter(String expectedKey) {
        this.expectedKey = expectedKey != null ? expectedKey : "";
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String key = request.getHeader("X-Internal-Key");
            if (StringUtils.hasText(expectedKey)) {
                // Producción: exigir X-Internal-Key válida; si falta o no coincide → 401
                if (key != null && key.equals(expectedKey)) {
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            "internal", null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_SERVICE")));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } else {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid X-Internal-Key\"}");
                    return;
                }
            } else {
                // Desarrollo: sin key configurada, aceptar (no usar en producción)
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        "internal", null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_SERVICE")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        filterChain.doFilter(request, response);
    }
}
