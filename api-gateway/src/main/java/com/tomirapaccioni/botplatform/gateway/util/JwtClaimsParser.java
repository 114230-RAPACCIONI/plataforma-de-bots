package com.tomirapaccioni.botplatform.gateway.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Utilidad para parsear JWT y extraer claims (roles) en el gateway.
 * Usa el mismo secret que identity-service para validar tokens.
 */
@Slf4j
public final class JwtClaimsParser {

    public static final String CLAIM_ROLES = "roles";
    public static final String ROLE_SUPER_ADMIN = "ROLE_SUPER_ADMIN";

    private JwtClaimsParser() {
    }

    /**
     * Indica si el token JWT contiene el rol ROLE_SUPER_ADMIN.
     *
     * @param token  token completo (Bearer prefix opcional, se ignora)
     * @param secret mismo secret que identity-service (JWT_SECRET)
     * @return true si el token es válido y contiene ROLE_SUPER_ADMIN
     */
    public static boolean hasSuperAdminRole(String token, String secret) {
        if (!StringUtils.hasText(token) || !StringUtils.hasText(secret)) {
            return false;
        }
        String trimmed = token.trim();
        if (trimmed.startsWith("Bearer ")) {
            trimmed = trimmed.substring(7).trim();
        }
        if (trimmed.isEmpty()) {
            return false;
        }
        try {
            SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(trimmed).getPayload();
            List<?> roles = claims.get(CLAIM_ROLES, List.class);
            return roles != null && roles.contains(ROLE_SUPER_ADMIN);
        } catch (Exception e) {
            log.debug("JWT parse failed or missing roles: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Extrae el userId del JWT (actor para auditoría de acciones admin).
     *
     * @param token  token Bearer (opcional el prefijo)
     * @param secret mismo secret que identity-service
     * @return userId o null si no válido o no presente
     */
    public static Long extractUserId(String token, String secret) {
        if (!StringUtils.hasText(token) || !StringUtils.hasText(secret)) {
            return null;
        }
        String trimmed = token.trim();
        if (trimmed.startsWith("Bearer ")) {
            trimmed = trimmed.substring(7).trim();
        }
        if (trimmed.isEmpty()) return null;
        try {
            SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(trimmed).getPayload();
            Object userIdObj = claims.get("userId");
            if (userIdObj instanceof Number) return ((Number) userIdObj).longValue();
            return null;
        } catch (Exception e) {
            log.debug("JWT parse failed for userId: {}", e.getMessage());
            return null;
        }
    }
}
