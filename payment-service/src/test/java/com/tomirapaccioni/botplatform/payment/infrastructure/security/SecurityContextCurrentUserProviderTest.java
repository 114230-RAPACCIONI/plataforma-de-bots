package com.tomirapaccioni.botplatform.payment.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityContextCurrentUserProviderTest {

    private SecurityContextCurrentUserProvider provider;

    @BeforeEach
    void setUp() {
        provider = new SecurityContextCurrentUserProvider();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("GIVEN authenticated user with Long principal WHEN getCurrentUserId THEN returns userId")
    void givenAuthenticatedUserWithLongPrincipal_whenGetCurrentUserId_thenReturnsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null, Collections.emptyList()));

        Long result = provider.getCurrentUserId();

        assertThat(result).isEqualTo(42L);
    }

    @Test
    @DisplayName("GIVEN no authentication WHEN getCurrentUserId THEN returns null")
    void givenNoAuthentication_whenGetCurrentUserId_thenReturnsNull() {
        Long result = provider.getCurrentUserId();

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("GIVEN auth with non-Long principal WHEN getCurrentUserId THEN returns null")
    void givenAuthWithNonLongPrincipal_whenGetCurrentUserId_thenReturnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@email.com", null, Collections.emptyList()));

        Long result = provider.getCurrentUserId();

        assertThat(result).isNull();
    }
}
