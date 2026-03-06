package com.tomirapaccioni.botplatform.botcatalog.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CurrentUserProvider")
class CurrentUserProviderTest {

    private final CurrentUserProvider provider = new CurrentUserProvider();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId - sin auth retorna null")
    void getCurrentUserId_noAuth_returnsNull() {
        assertThat(provider.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId - con Long principal retorna userId")
    void getCurrentUserId_withLongPrincipal_returnsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null, Collections.emptyList()));

        assertThat(provider.getCurrentUserId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("getCurrentUserId - con principal no Long retorna null")
    void getCurrentUserId_withNonLongPrincipal_returnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null, Collections.emptyList()));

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
