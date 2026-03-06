package com.tomirapaccioni.botplatform.apikey.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CurrentUserProvider")
class CurrentUserProviderTest {

    private CurrentUserProvider provider;

    @BeforeEach
    void setUp() {
        provider = new CurrentUserProvider();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId - sin autenticación retorna null")
    void getCurrentUserId_noAuth_returnsNull() {
        assertThat(provider.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId - con Long como principal retorna userId")
    void getCurrentUserId_withLongPrincipal_returnsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null, Collections.emptyList()));

        assertThat(provider.getCurrentUserId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("getCurrentUserId - con otro tipo de principal retorna null")
    void getCurrentUserId_withNonLongPrincipal_returnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("username", null, Collections.emptyList()));

        assertThat(provider.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId - principal null retorna null")
    void getCurrentUserId_nullPrincipal_returnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(null, null, Collections.emptyList()));

        assertThat(provider.getCurrentUserId()).isNull();
    }
}
