package com.tomirapaccioni.botplatform.apikey.infrastructure.security;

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
    @DisplayName("getUserIdFromToken - token válido con Long retorna userId")
    void getUserIdFromToken_validTokenWithLong_returnsUserId() {
        String token = createToken(42L, new Date(System.currentTimeMillis() + 3600_000), "access");
        assertThat(validator.getUserIdFromToken("Bearer " + token)).isEqualTo(42L);
    }

    @Test
    @DisplayName("getUserIdFromToken - token sin Bearer retorna userId")
    void getUserIdFromToken_tokenWithoutBearer_returnsUserId() {
        String token = createToken(7L, new Date(System.currentTimeMillis() + 3600_000), "access");
        assertThat(validator.getUserIdFromToken(token)).isEqualTo(7L);
    }

    @Test
    @DisplayName("getUserIdFromToken - token null retorna null")
    void getUserIdFromToken_nullToken_returnsNull() {
        assertThat(validator.getUserIdFromToken(null)).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - token blank retorna null")
    void getUserIdFromToken_blankToken_returnsNull() {
        assertThat(validator.getUserIdFromToken("   ")).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - token inválido retorna null")
    void getUserIdFromToken_invalidToken_returnsNull() {
        assertThat(validator.getUserIdFromToken("Bearer invalid.jwt.here")).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - userId como Integer retorna Long")
    void getUserIdFromToken_integerUserId_returnsLong() {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .claim("userId", 100)
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
        assertThat(validator.getUserIdFromToken("Bearer " + token)).isEqualTo(100L);
    }

    @Test
    @DisplayName("isValidAccessToken - token válido retorna true")
    void isValidAccessToken_validToken_returnsTrue() {
        String token = createToken(1L, new Date(System.currentTimeMillis() + 3600_000), "access");
        assertThat(validator.isValidAccessToken("Bearer " + token)).isTrue();
    }

    @Test
    @DisplayName("isValidAccessToken - token expirado retorna false")
    void isValidAccessToken_expiredToken_returnsFalse() {
        String token = createToken(1L, new Date(System.currentTimeMillis() - 1000), "access");
        assertThat(validator.isValidAccessToken("Bearer " + token)).isFalse();
    }

    @Test
    @DisplayName("isValidAccessToken - token null retorna false")
    void isValidAccessToken_nullToken_returnsFalse() {
        assertThat(validator.isValidAccessToken(null)).isFalse();
    }

    @Test
    @DisplayName("isValidAccessToken - token inválido retorna false")
    void isValidAccessToken_invalidToken_returnsFalse() {
        assertThat(validator.isValidAccessToken("Bearer invalid")).isFalse();
    }
}
