package com.tomirapaccioni.botplatform.identity.infrastructure.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;

    private static final String SECRET = "mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";
    private static final Long USER_ID = 1L;
    private static final String EMAIL = "user@test.com";

    @BeforeEach
    void setUp() {
        tokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(tokenProvider, "secret", SECRET);
        ReflectionTestUtils.setField(tokenProvider, "expiration", 3600000L);
        ReflectionTestUtils.setField(tokenProvider, "refreshExpiration", 604800000L);
    }

    @Test
    void generateToken_returnsValidToken() {
        String token = tokenProvider.generateToken(USER_ID, EMAIL);

        assertThat(token).isNotBlank();
        assertThat(tokenProvider.extractUserId(token)).isEqualTo(USER_ID);
        assertThat(tokenProvider.extractEmail(token)).isEqualTo(EMAIL);
        assertThat(tokenProvider.validateToken(token, EMAIL)).isTrue();
    }

    @Test
    void generateRefreshToken_returnsValidRefreshToken() {
        String refreshToken = tokenProvider.generateRefreshToken(USER_ID, EMAIL);

        assertThat(refreshToken).isNotBlank();
        assertThat(tokenProvider.extractUserId(refreshToken)).isEqualTo(USER_ID);
        assertThat(tokenProvider.validateRefreshToken(refreshToken, EMAIL)).isTrue();
    }

    @Test
    void validateToken_whenWrongEmail_returnsFalse() {
        String token = tokenProvider.generateToken(USER_ID, EMAIL);

        assertThat(tokenProvider.validateToken(token, "other@test.com")).isFalse();
    }

    @Test
    void validateRefreshToken_whenAccessToken_returnsFalse() {
        String accessToken = tokenProvider.generateToken(USER_ID, EMAIL);

        assertThat(tokenProvider.validateRefreshToken(accessToken, EMAIL)).isFalse();
    }

    @Test
    void extractUserId_whenInvalidToken_throws() {
        assertThatThrownBy(() -> tokenProvider.extractUserId("invalid")).isNotNull();
    }

    @Test
    void generateToken_withSuperAdmin_includesRoleAndHasSuperAdminRoleReturnsTrue() {
        String token = tokenProvider.generateToken(USER_ID, EMAIL, true);

        assertThat(token).isNotBlank();
        assertThat(tokenProvider.hasSuperAdminRole(token)).isTrue();
        assertThat(tokenProvider.extractUserId(token)).isEqualTo(USER_ID);
    }

    @Test
    void generateToken_withoutSuperAdmin_hasSuperAdminRoleReturnsFalse() {
        String token = tokenProvider.generateToken(USER_ID, EMAIL, false);

        assertThat(tokenProvider.hasSuperAdminRole(token)).isFalse();
    }
}
