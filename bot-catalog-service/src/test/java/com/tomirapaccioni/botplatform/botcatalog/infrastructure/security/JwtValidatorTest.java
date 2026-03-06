package com.tomirapaccioni.botplatform.botcatalog.infrastructure.security;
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
    @DisplayName("getUserIdFromToken - token null retorna null")
    void getUserIdFromToken_null_returnsNull() {
        assertThat(validator.getUserIdFromToken(null)).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - token vacío retorna null")
    void getUserIdFromToken_blank_returnsNull() {
        assertThat(validator.getUserIdFromToken("")).isNull();
        assertThat(validator.getUserIdFromToken("   ")).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - token inválido retorna null")
    void getUserIdFromToken_invalid_returnsNull() {
        assertThat(validator.getUserIdFromToken("invalid-token")).isNull();
        assertThat(validator.getUserIdFromToken("Bearer invalid")).isNull();
    }

    @Test
    @DisplayName("getUserIdFromToken - token válido con userId Long retorna userId")
    void getUserIdFromToken_validLong_returnsUserId() {
        String token = createToken(123L, "access", new Date(System.currentTimeMillis() + 3600000));
        assertThat(validator.getUserIdFromToken("Bearer " + token)).isEqualTo(123L);
        assertThat(validator.getUserIdFromToken(token)).isEqualTo(123L);
    }

    @Test
    @DisplayName("getUserIdFromToken - token válido con userId Integer retorna userId")
    void getUserIdFromToken_validInteger_returnsUserId() {
        String token = Jwts.builder()
                .subject("user")
                .claim("userId", 456)
                .claim("type", "access")
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
        assertThat(validator.getUserIdFromToken("Bearer " + token)).isEqualTo(456L);
    }

    @Test
    @DisplayName("isValidAccessToken - token null retorna false")
    void isValidAccessToken_null_returnsFalse() {
        assertThat(validator.isValidAccessToken(null)).isFalse();
    }

    @Test
    @DisplayName("isValidAccessToken - token expirado retorna false")
    void isValidAccessToken_expired_returnsFalse() {
        String token = createToken(1L, "access", new Date(System.currentTimeMillis() - 1000));
        assertThat(validator.isValidAccessToken("Bearer " + token)).isFalse();
    }

    @Test
    @DisplayName("isValidAccessToken - token válido retorna true")
    void isValidAccessToken_valid_returnsTrue() {
        String token = createToken(1L, "access", new Date(System.currentTimeMillis() + 3600000));
        assertThat(validator.isValidAccessToken("Bearer " + token)).isTrue();
    }

    private String createToken(Long userId, String type, Date expiration) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("user")
                .claim("userId", userId)
                .claim("type", type)
                .expiration(expiration)
                .signWith(key)
                .compact();
    }
}
