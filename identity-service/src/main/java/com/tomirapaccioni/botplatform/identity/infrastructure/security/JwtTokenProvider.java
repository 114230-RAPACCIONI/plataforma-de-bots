package com.tomirapaccioni.botplatform.identity.infrastructure.security;

import com.tomirapaccioni.botplatform.identity.application.port.TokenProvider;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Slf4j
@Component
public class JwtTokenProvider implements TokenProvider {

    @Value("${jwt.secret:mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong}")
    private String secret;

    @Value("${jwt.expiration:1800000}")
    private Long expiration;

    @Value("${jwt.refresh-expiration:604800000}")
    private Long refreshExpiration;

    public static final String CLAIM_ROLES = "roles";
    public static final String ROLE_SUPER_ADMIN = "ROLE_SUPER_ADMIN";

    @Override
    public String generateToken(Long userId, String email, boolean superAdmin) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("email", email);
        claims.put("type", "access");
        if (superAdmin) {
            claims.put(CLAIM_ROLES, List.of(ROLE_SUPER_ADMIN));
        }
        return createToken(claims, email, expiration);
    }

    @Override
    public String generateRefreshToken(Long userId, String email) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("email", email);
        claims.put("type", "refresh");
        return createToken(claims, email, refreshExpiration);
    }

    private String createToken(Map<String, Object> claims, String subject, long expirationMs) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public Claims extractAllClaims(String token) {
        return Jwts.parser().verifyWith(getSigningKey()).build().parseSignedClaims(token).getPayload();
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        return claimsResolver.apply(extractAllClaims(token));
    }

    @Override
    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    @Override
    public Long extractUserId(String token) {
        Claims claims = extractAllClaims(token);
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Integer) return ((Integer) userIdObj).longValue();
        if (userIdObj instanceof Long) return (Long) userIdObj;
        return null;
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private String extractTokenType(String token) {
        Object type = extractAllClaims(token).get("type");
        return type != null ? type.toString() : null;
    }

    private boolean isTokenExpired(String token) {
        try {
            return extractExpiration(token).before(new Date());
        } catch (Exception e) {
            return true;
        }
    }

    @Override
    public Boolean validateToken(String token, String email) {
        try {
            String tokenEmail = extractEmail(token);
            String type = extractTokenType(token);
            boolean isAccess = (type == null || "access".equals(type));
            return tokenEmail.equals(email) && isAccess && !isTokenExpired(token);
        } catch (Exception e) {
            log.debug("Token inválido o expirado: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public Boolean validateRefreshToken(String token, String email) {
        try {
            String tokenEmail = extractEmail(token);
            String type = extractTokenType(token);
            return "refresh".equals(type) && tokenEmail.equals(email) && !isTokenExpired(token);
        } catch (Exception e) {
            log.debug("Refresh token inválido o expirado: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean hasSuperAdminRole(String token) {
        try {
            List<?> roles = extractAllClaims(token).get(CLAIM_ROLES, List.class);
            return roles != null && roles.contains(ROLE_SUPER_ADMIN);
        } catch (Exception e) {
            log.debug("Token sin roles o inválido: {}", e.getMessage());
            return false;
        }
    }
}
