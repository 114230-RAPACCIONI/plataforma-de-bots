package com.tomirapaccioni.botplatform.gateway.util;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtClaimsParserTest {

    private static final String SECRET = "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";

    @Test
    void hasSuperAdminRole_whenTokenHasRole_returnsTrue() {
        String token = createTokenWithRoles(List.of(JwtClaimsParser.ROLE_SUPER_ADMIN));

        boolean result = JwtClaimsParser.hasSuperAdminRole("Bearer " + token, SECRET);

        assertThat(result).isTrue();
    }

    @Test
    void hasSuperAdminRole_whenTokenWithoutBearerPrefix_returnsTrue() {
        String token = createTokenWithRoles(List.of(JwtClaimsParser.ROLE_SUPER_ADMIN));

        boolean result = JwtClaimsParser.hasSuperAdminRole(token, SECRET);

        assertThat(result).isTrue();
    }

    @Test
    void hasSuperAdminRole_whenTokenHasNoRoles_returnsFalse() {
        String token = createTokenWithRoles(null);

        boolean result = JwtClaimsParser.hasSuperAdminRole("Bearer " + token, SECRET);

        assertThat(result).isFalse();
    }

    @Test
    void hasSuperAdminRole_whenTokenHasOtherRole_returnsFalse() {
        String token = createTokenWithRoles(List.of("ROLE_USER"));

        boolean result = JwtClaimsParser.hasSuperAdminRole("Bearer " + token, SECRET);

        assertThat(result).isFalse();
    }

    @Test
    void hasSuperAdminRole_whenTokenEmpty_returnsFalse() {
        assertThat(JwtClaimsParser.hasSuperAdminRole("", SECRET)).isFalse();
        assertThat(JwtClaimsParser.hasSuperAdminRole("Bearer ", SECRET)).isFalse();
    }

    @Test
    void hasSuperAdminRole_whenSecretEmpty_returnsFalse() {
        String token = createTokenWithRoles(List.of(JwtClaimsParser.ROLE_SUPER_ADMIN));
        assertThat(JwtClaimsParser.hasSuperAdminRole(token, "")).isFalse();
    }

    @Test
    void hasSuperAdminRole_whenTokenInvalid_returnsFalse() {
        assertThat(JwtClaimsParser.hasSuperAdminRole("invalid.jwt.token", SECRET)).isFalse();
    }

    @Test
    void extractUserId_whenTokenValid_returnsUserId() {
        String token = createTokenWithUserId(42L);

        Long result = JwtClaimsParser.extractUserId("Bearer " + token, SECRET);

        assertThat(result).isEqualTo(42L);
    }

    @Test
    void extractUserId_whenTokenInvalid_returnsNull() {
        assertThat(JwtClaimsParser.extractUserId("invalid", SECRET)).isNull();
        assertThat(JwtClaimsParser.extractUserId("", SECRET)).isNull();
    }

    @Test
    void extractUserId_whenTokenWithoutUserIdClaim_returnsNull() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .subject("u@test.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();

        Long result = JwtClaimsParser.extractUserId("Bearer " + token, SECRET);

        assertThat(result).isNull();
    }

    private String createTokenWithUserId(long userId) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("u@test.com")
                .claim("userId", userId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();
    }

    private String createTokenWithRoles(List<String> roles) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject("admin@test.com")
                .claim("userId", 1L)
                .claim("email", "admin@test.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key);
        if (roles != null) {
            builder.claim(JwtClaimsParser.CLAIM_ROLES, roles);
        }
        return builder.compact();
    }
}
