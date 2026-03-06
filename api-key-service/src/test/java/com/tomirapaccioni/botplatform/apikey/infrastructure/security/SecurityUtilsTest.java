package com.tomirapaccioni.botplatform.apikey.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SecurityUtils")
class SecurityUtilsTest {

    @BeforeEach
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId - autenticado con Long retorna userId")
    void getCurrentUserId_authenticatedWithLong_returnsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null, Collections.emptyList()));

        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("getCurrentUserId - sin autenticación retorna null")
    void getCurrentUserId_noAuth_returnsNull() {
        SecurityContextHolder.clearContext();
        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId - principal no es Long retorna null")
    void getCurrentUserId_principalNotLong_returnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null, Collections.emptyList()));

        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId - principal null retorna null")
    void getCurrentUserId_principalNull_returnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(null, null, Collections.emptyList()));

        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }
}
