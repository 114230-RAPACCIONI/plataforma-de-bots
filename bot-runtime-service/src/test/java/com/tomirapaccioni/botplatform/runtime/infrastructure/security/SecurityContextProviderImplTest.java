package com.tomirapaccioni.botplatform.runtime.infrastructure.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SecurityContextProviderImpl")
class SecurityContextProviderImplTest {

    private final SecurityContextProviderImpl provider = new SecurityContextProviderImpl();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId retorna null cuando no hay autenticación")
    void getCurrentUserId_sinAuth_retornaNull() {
        SecurityContextHolder.clearContext();
        assertThat(provider.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId retorna null cuando principal no es Long")
    void getCurrentUserId_principalNoLong_retornaNull() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null));
        assertThat(provider.getCurrentUserId()).isNull();
    }

    @Test
    @DisplayName("getCurrentUserId retorna userId cuando principal es Long")
    void getCurrentUserId_principalLong_retornaUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null));
        assertThat(provider.getCurrentUserId()).isEqualTo(42L);
    }
}
