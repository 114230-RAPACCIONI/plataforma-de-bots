package com.tomirapaccioni.botplatform.notification.infrastructure.security;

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
 * En producción: key obligatoria (si no está configurada o no coincide → 401).
 * En dev: si no está configurada, acepta cualquier llamada.
 */
public class InternalKeyAuthenticationFilter extends OncePerRequestFilter {

    private final String expectedKey;
    private final boolean requireKeyInProd;

    public InternalKeyAuthenticationFilter(String expectedKey, boolean requireKeyInProd) {
        this.expectedKey = expectedKey != null ? expectedKey : "";
        this.requireKeyInProd = requireKeyInProd;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        // Health/liveness no debe exigir X-Internal-Key (Docker/K8s)
        String path = request.getRequestURI();
        if (path != null && path.startsWith("/actuator")) {
            filterChain.doFilter(request, response);
            return;
        }
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            if (requireKeyInProd && !StringUtils.hasText(expectedKey)) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Missing or invalid X-Internal-Key\"}");
                return;
            }
            String key = request.getHeader("X-Internal-Key");
            if (StringUtils.hasText(expectedKey)) {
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
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        "internal", null, Collections.singletonList(new SimpleGrantedAuthority("ROLE_SERVICE")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        filterChain.doFilter(request, response);
    }
}
