package com.tomirapaccioni.botplatform.gateway.filter;

import com.tomirapaccioni.botplatform.gateway.util.GatewayResponseUtils;
import com.tomirapaccioni.botplatform.gateway.util.JwtClaimsParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Para rutas /api/v1/admin/** exige JWT con rol ROLE_SUPER_ADMIN.
 * Si no hay token o no tiene el rol, responde 401 o 403 con CORS.
 */
@Slf4j
@Component
public class SuperAdminAuthGlobalFilter implements GlobalFilter, Ordered {

    private static final String ADMIN_PATH_PREFIX = "/api/v1/admin";
    private static final String AUTHORIZATION = "Authorization";

    private final String jwtSecret;
    private final String corsAllowedOrigins;

    public SuperAdminAuthGlobalFilter(
            @Value("${app.jwt.secret:${JWT_SECRET:mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong}}") String jwtSecret,
            @Value("${CORS_ALLOWED_ORIGINS:http://localhost:4200,http://localhost:3000,http://localhost:5173,http://127.0.0.1:4200}") String corsAllowedOrigins) {
        this.jwtSecret = jwtSecret != null ? jwtSecret : "";
        this.corsAllowedOrigins = corsAllowedOrigins != null ? corsAllowedOrigins : "";
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (!path.startsWith(ADMIN_PATH_PREFIX)) {
            return chain.filter(exchange);
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(AUTHORIZATION);
        if (!StringUtils.hasText(authHeader)) {
            log.warn("Admin access denied: missing Authorization for path {}", path);
            return GatewayResponseUtils.writeJsonErrorWithCors(exchange, HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED", "Se requiere token de autenticación para acceder al panel de administración.", corsAllowedOrigins);
        }

        if (!JwtClaimsParser.hasSuperAdminRole(authHeader, jwtSecret)) {
            log.warn("Admin access denied: token without ROLE_SUPER_ADMIN for path {}", path);
            return GatewayResponseUtils.writeJsonErrorWithCors(exchange, HttpStatus.FORBIDDEN,
                    "FORBIDDEN", "Acceso denegado. Se requiere rol de super administrador.", corsAllowedOrigins);
        }

        Long adminUserId = JwtClaimsParser.extractUserId(authHeader, jwtSecret);
        if (adminUserId != null) {
            ServerHttpRequest mutated = exchange.getRequest().mutate()
                    .header("X-Admin-User-Id", String.valueOf(adminUserId))
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        }
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
