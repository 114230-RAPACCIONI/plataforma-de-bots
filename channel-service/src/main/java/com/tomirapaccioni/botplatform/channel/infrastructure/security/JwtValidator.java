package com.tomirapaccioni.botplatform.channel.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Validador JWT del channel-service. Fail-secure: si JWT_SECRET no esta configurado,
 * rechaza todas las requests (no fallback a default inseguro).
 */
@Slf4j
@Component
public class JwtValidator {

    @Value("${jwt.secret:}")
    private String secret;

    public Long getUserIdFromToken(String bearerToken) {
        Claims claims = parseClaims(bearerToken);
        if (claims == null) return null;
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Integer) return ((Integer) userIdObj).longValue();
        if (userIdObj instanceof Long) return (Long) userIdObj;
        if (userIdObj instanceof Number) return ((Number) userIdObj).longValue();
        return null;
    }

    public boolean isValidAccessToken(String bearerToken) {
        Claims claims = parseClaims(bearerToken);
        if (claims == null) return false;
        String type = claims.get("type", String.class);
        if (type != null && !"access".equals(type)) return false;
        return claims.getExpiration() != null && !claims.getExpiration().before(new java.util.Date());
    }

    private Claims parseClaims(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) return null;
        if (secret == null || secret.isBlank()) {
            log.warn("channel-service: JWT_SECRET no esta configurado; rechazando JWT por seguridad.");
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

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
