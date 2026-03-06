package com.tomirapaccioni.botplatform.runtime.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SecurityUtils")
class SecurityUtilsTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId retorna null cuando no hay autenticación")
    void getCurrentUserId_sinAuth_retornaNull() {
        SecurityContextHolder.clearContext();
        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId retorna null cuando principal null")
    void getCurrentUserId_principalNull_retornaNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(null, null));
        assertThat(SecurityUtils.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId retorna Long cuando principal es Long")
    void getCurrentUserId_principalLong_retornaLong() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(100L, null));
        assertThat(SecurityUtils.getCurrentUserId()).isEqualTo(100L);
    }
}
