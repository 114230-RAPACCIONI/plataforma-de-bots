package com.tomirapaccioni.botplatform.admin.config.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Filtro JWT del admin-service.
 *
 * Verifica el bearer token, extrae userId + roles y los coloca en el SecurityContext.
 * Para que el endpoint requiera ROLE_SUPER_ADMIN, basta con anotar @PreAuthorize o usar
 * authorizeHttpRequests().hasRole("SUPER_ADMIN") en SecurityConfig.
 *
 * IMPORTANTE: Spring Security agrega automaticamente el prefijo "ROLE_" al hacer hasRole.
 * Por eso aqui generamos GrantedAuthority sin prefijo ROLE_ si el claim ya lo tiene,
 * o lo agregamos si no lo tiene.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtValidator jwtValidator;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ") && jwtValidator.isValidAccessToken(authHeader)) {
            Long userId = jwtValidator.getUserIdFromToken(authHeader);
            List<String> roles = jwtValidator.getRolesFromToken(authHeader);
            if (userId != null) {
                List<GrantedAuthority> authorities = new ArrayList<>();
                for (String r : roles) {
                    if (r == null || r.isBlank()) continue;
                    String role = r.startsWith("ROLE_") ? r : "ROLE_" + r;
                    authorities.add(new SimpleGrantedAuthority(role));
                }
                UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities);
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }
        filterChain.doFilter(request, response);
    }
}
