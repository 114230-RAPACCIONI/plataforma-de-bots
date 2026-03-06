package com.tomirapaccioni.botplatform.payment.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityUtilsTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getCurrentUserId_whenAuthenticatedWithLong_returnsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null, Collections.emptyList()));

        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo(42L);
    }

    @Test
    void getCurrentUserId_whenNoAuth_returnsNull() {
        SecurityContextHolder.clearContext();
        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    void getCurrentUserId_whenPrincipalNotLong_returnsNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null, Collections.emptyList()));

        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }
}
