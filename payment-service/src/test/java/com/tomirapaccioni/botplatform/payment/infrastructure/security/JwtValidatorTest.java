package com.tomirapaccioni.botplatform.payment.infrastructure.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtValidatorTest {

    private static final String SECRET = "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";
    private JwtValidator validator;

    @BeforeEach
    void setUp() {
        validator = new JwtValidator();
        ReflectionTestUtils.setField(validator, "secret", SECRET);
    }

    private static String createToken(Long userId, Date expiration, String type) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .claim("userId", userId)
                .claim("type", type != null ? type : "access")
                .expiration(expiration != null ? expiration : new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
    }

    @Test
    void getUserIdFromToken_validTokenWithLongUserId_returnsUserId() {
        String token = createToken(42L, new Date(System.currentTimeMillis() + 3600_000), "access");
        assertThat(validator.getUserIdFromToken("Bearer " + token)).isEqualTo(42L);
    }

    @Test
    void getUserIdFromToken_validTokenWithoutBearerPrefix_returnsUserId() {
        String token = createToken(7L, new Date(System.currentTimeMillis() + 3600_000), "access");
        assertThat(validator.getUserIdFromToken(token)).isEqualTo(7L);
    }

    @Test
    void getUserIdFromToken_nullToken_returnsNull() {
        assertThat(validator.getUserIdFromToken(null)).isNull();
    }

    @Test
    void getUserIdFromToken_blankToken_returnsNull() {
        assertThat(validator.getUserIdFromToken("   ")).isNull();
    }

    @Test
    void getUserIdFromToken_invalidToken_returnsNull() {
        assertThat(validator.getUserIdFromToken("Bearer invalid.jwt.here")).isNull();
    }

    @Test
    void getUserIdFromToken_tokenWithIntegerUserId_returnsLong() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .claim("userId", 100)
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
        assertThat(validator.getUserIdFromToken("Bearer " + token)).isEqualTo(100L);
    }

    @Test
    void isValidAccessToken_validToken_returnsTrue() {
        String token = createToken(1L, new Date(System.currentTimeMillis() + 3600_000), "access");
        assertThat(validator.isValidAccessToken("Bearer " + token)).isTrue();
    }

    @Test
    void isValidAccessToken_expiredToken_returnsFalse() {
        String token = createToken(1L, new Date(System.currentTimeMillis() - 1000), "access");
        assertThat(validator.isValidAccessToken("Bearer " + token)).isFalse();
    }

    @Test
    void isValidAccessToken_nullToken_returnsFalse() {
        assertThat(validator.isValidAccessToken(null)).isFalse();
    }

    @Test
    void isValidAccessToken_invalidToken_returnsFalse() {
        assertThat(validator.isValidAccessToken("Bearer invalid")).isFalse();
    }
}
