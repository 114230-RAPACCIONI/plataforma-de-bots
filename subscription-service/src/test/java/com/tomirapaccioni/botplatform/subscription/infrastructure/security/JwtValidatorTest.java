package com.tomirapaccioni.botplatform.subscription.infrastructure.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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

    @Nested
    @DisplayName("getUserIdFromToken")
    class GetUserIdFromToken {

        @Test
        void givenValidTokenWithLongUserId_whenGetUserId_thenReturnsUserId() {
            String token = createToken(42L, new Date(System.currentTimeMillis() + 3600_000), "access");

            Long result = validator.getUserIdFromToken("Bearer " + token);

            assertThat(result).isEqualTo(42L);
        }

        @Test
        void givenValidTokenWithoutBearerPrefix_whenGetUserId_thenReturnsUserId() {
            String token = createToken(7L, new Date(System.currentTimeMillis() + 3600_000), "access");

            Long result = validator.getUserIdFromToken(token);

            assertThat(result).isEqualTo(7L);
        }

        @Test
        void givenNullToken_whenGetUserId_thenReturnsNull() {
            assertThat(validator.getUserIdFromToken(null)).isNull();
        }

        @Test
        void givenBlankToken_whenGetUserId_thenReturnsNull() {
            assertThat(validator.getUserIdFromToken("   ")).isNull();
        }

        @Test
        void givenInvalidToken_whenGetUserId_thenReturnsNull() {
            assertThat(validator.getUserIdFromToken("Bearer invalid.jwt.here")).isNull();
        }

        @Test
        void givenTokenWithIntegerUserId_whenGetUserId_thenReturnsLong() {
            SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
            String token = Jwts.builder()
                    .claim("userId", Integer.valueOf(100))
                    .expiration(new Date(System.currentTimeMillis() + 3600_000))
                    .signWith(key)
                    .compact();

            Long result = validator.getUserIdFromToken("Bearer " + token);

            assertThat(result).isEqualTo(100L);
        }
    }

    @Nested
    @DisplayName("isValidAccessToken")
    class IsValidAccessToken {

        @Test
        void givenValidAccessToken_whenIsValid_thenReturnsTrue() {
            String token = createToken(1L, new Date(System.currentTimeMillis() + 3600_000), "access");

            boolean result = validator.isValidAccessToken("Bearer " + token);

            assertThat(result).isTrue();
        }

        @Test
        void givenValidTokenWithNullType_whenIsValid_thenReturnsTrue() {
            SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
            String token = Jwts.builder()
                    .claim("userId", 1L)
                    .expiration(new Date(System.currentTimeMillis() + 3600_000))
                    .signWith(key)
                    .compact();

            boolean result = validator.isValidAccessToken("Bearer " + token);

            assertThat(result).isTrue();
        }

        @Test
        void givenExpiredToken_whenIsValid_thenReturnsFalse() {
            String token = createToken(1L, new Date(System.currentTimeMillis() - 1000), "access");

            boolean result = validator.isValidAccessToken("Bearer " + token);

            assertThat(result).isFalse();
        }

        @Test
        void givenNullToken_whenIsValid_thenReturnsFalse() {
            assertThat(validator.isValidAccessToken(null)).isFalse();
        }

        @Test
        void givenBlankToken_whenIsValid_thenReturnsFalse() {
            assertThat(validator.isValidAccessToken("")).isFalse();
        }

        @Test
        void givenInvalidToken_whenIsValid_thenReturnsFalse() {
            assertThat(validator.isValidAccessToken("Bearer invalid")).isFalse();
        }
    }
}
