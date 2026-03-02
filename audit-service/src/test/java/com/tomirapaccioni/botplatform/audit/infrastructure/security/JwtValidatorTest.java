package com.tomirapaccioni.botplatform.audit.infrastructure.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("JwtValidator")
class JwtValidatorTest {

    private static final String SECRET = "testSecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";
    private JwtValidator validator;

    @BeforeEach
    void setUp() {
        validator = new JwtValidator();
        ReflectionTestUtils.setField(validator, "secret", SECRET);
    }

    @Test
    @DisplayName("getUserIdFromToken - token válido con userId Long")
    void getUserIdFromToken_validTokenWithLong_returnsUserId() {
        String token = createToken(10L, "access", 3600);
        String bearer = "Bearer " + token;

        Long userId = validator.getUserIdFromToken(bearer);

        assertThat(userId).isEqualTo(10L);
    }

    @Test
    @DisplayName("getUserIdFromToken - token válido con userId Integer")
    void getUserIdFromToken_validTokenWithInteger_returnsUserId() {
        String token = createTokenWithIntegerUserId(10, "access", 3600);

        Long userId = validator.getUserIdFromToken("Bearer " + token);

        assertThat(userId).isEqualTo(10L);
    }

    @Test
    @DisplayName("getUserIdFromToken - token null -> null")
    void getUserIdFromToken_null_returnsNull() {
        assertThat(validator.getUserIdFromToken(null)).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - token inválido -> null")
    void getUserIdFromToken_invalid_returnsNull() {
        assertThat(validator.getUserIdFromToken("Bearer invalid-token")).isNull();
    }

    @Test
    @DisplayName("isValidAccessToken - token válido -> true")
    void isValidAccessToken_valid_returnsTrue() {
        String token = createToken(1L, "access", 3600);
        assertThat(validator.isValidAccessToken("Bearer " + token)).isTrue();
    }

    @Test
    @DisplayName("isValidAccessToken - token expirado -> false")
    void isValidAccessToken_expired_returnsFalse() {
        String token = createToken(1L, "access", -3600);
        assertThat(validator.isValidAccessToken("Bearer " + token)).isFalse();
    }

    @Test
    @DisplayName("isValidAccessToken - token null -> false")
    void isValidAccessToken_null_returnsFalse() {
        assertThat(validator.isValidAccessToken(null)).isFalse();
    }

    private String createToken(Long userId, String type, long expirySeconds) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .claim("userId", userId)
                .claim("type", type)
                .expiration(new Date(System.currentTimeMillis() + expirySeconds * 1000))
                .signWith(key)
                .compact();
    }

    private String createTokenWithIntegerUserId(int userId, String type, long expirySeconds) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .claim("userId", userId)
                .claim("type", type)
                .expiration(new Date(System.currentTimeMillis() + expirySeconds * 1000))
                .signWith(key)
                .compact();
    }
}
