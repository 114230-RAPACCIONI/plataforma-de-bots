package com.tomirapaccioni.botplatform.admin.config.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Validador JWT local del admin-service.
 *
 * Defense in depth: aunque el gateway ya filtra por ROLE_SUPER_ADMIN,
 * este validador exige que cualquier request al admin-service venga con un JWT firmado
 * con el mismo JWT_SECRET y con el rol adecuado. Si jwt.secret esta vacio,
 * NO firma con un default inseguro: rechaza todas las requests (fail-secure).
 */
@Slf4j
@Component
public class JwtValidator {

    @Value("${jwt.secret:}")
    private String secret;

    /** Parsea el JWT y retorna los claims, o null si la firma es invalida o el secret no esta configurado. */
    public Claims parseClaims(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) return null;
        if (secret == null || secret.isBlank()) {
            log.warn("admin-service: JWT_SECRET no esta configurado; rechazando JWT por seguridad.");
            return null;
        }
        String token = bearerToken.startsWith("Bearer ") ? bearerToken.substring(7).trim() : bearerToken.trim();
        if (token.isEmpty()) return null;
        try {
            return Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload();
        } catch (Exception e) {
            log.debug("JWT invalido: {}", e.getMessage());
            return null;
        }
    }

    /** Verifica que el JWT sea valido, no este expirado y sea de tipo access (no refresh). */
    public boolean isValidAccessToken(String bearerToken) {
        Claims claims = parseClaims(bearerToken);
        if (claims == null) return false;
        String type = claims.get("type", String.class);
        if (type != null && !"access".equals(type)) return false;
        return claims.getExpiration() != null && !claims.getExpiration().before(new java.util.Date());
    }

    /** Devuelve userId del JWT, o null. */
    public Long getUserIdFromToken(String bearerToken) {
        Claims claims = parseClaims(bearerToken);
        if (claims == null) return null;
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Integer) return ((Integer) userIdObj).longValue();
        if (userIdObj instanceof Long) return (Long) userIdObj;
        if (userIdObj instanceof Number) return ((Number) userIdObj).longValue();
        return null;
    }

    /**
     * Extrae los roles del JWT. Soporta:
     *   - claim "roles" como List<String> (formato actual)
     *   - claim "authorities" como List<String> (alternativo Spring)
     *   - claim "role" String unico (compatibilidad)
     */
    @SuppressWarnings("unchecked")
    public List<String> getRolesFromToken(String bearerToken) {
        Claims claims = parseClaims(bearerToken);
        if (claims == null) return Collections.emptyList();
        Object roles = claims.get("roles");
        if (roles instanceof List<?>) {
            List<String> out = new ArrayList<>();
            for (Object r : (List<?>) roles) if (r != null) out.add(r.toString());
            return out;
        }
        Object authorities = claims.get("authorities");
        if (authorities instanceof List<?>) {
            List<String> out = new ArrayList<>();
            for (Object r : (List<?>) authorities) if (r != null) out.add(r.toString());
            return out;
        }
        Object single = claims.get("role");
        if (single != null) return List.of(single.toString());
        return Collections.emptyList();
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
