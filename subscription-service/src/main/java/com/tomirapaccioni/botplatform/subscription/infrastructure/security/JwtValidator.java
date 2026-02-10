package com.tomirapaccioni.botplatform.subscription.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Component
public class JwtValidator {

    @Value("${jwt.secret:}")
    private String secret;

    public Long getUserIdFromToken(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) return null;
        String token = bearerToken.startsWith("Bearer ") ? bearerToken.substring(7).trim() : bearerToken.trim();
        if (token.isEmpty()) return null;
        try {
            Claims claims = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload();
            Object userIdObj = claims.get("userId");
            if (userIdObj instanceof Integer) return ((Integer) userIdObj).longValue();
            if (userIdObj instanceof Long) return (Long) userIdObj;
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public boolean isValidAccessToken(String bearerToken) {
        if (bearerToken == null || bearerToken.isBlank()) return false;
        String token = bearerToken.startsWith("Bearer ") ? bearerToken.substring(7).trim() : bearerToken.trim();
        try {
            Claims claims = Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload();
            String type = claims.get("type", String.class);
            boolean access = type == null || "access".equals(type);
            return access && !claims.getExpiration().before(new java.util.Date());
        } catch (Exception e) {
            return false;
        }
    }

    private SecretKey getSigningKey() {
        String s = (secret != null && !secret.isBlank()) ? secret : "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";
        return Keys.hmacShaKeyFor(s.getBytes(StandardCharsets.UTF_8));
    }
}
