package com.tomirapaccioni.botplatform.audit.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CurrentUserProvider")
class CurrentUserProviderTest {

    private final CurrentUserProvider provider = new CurrentUserProvider();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId - sin autenticación -> empty")
    void getCurrentUserId_noAuth_returnsEmpty() {
        SecurityContextHolder.clearContext();

        var result = provider.getCurrentUserId();

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("getCurrentUserId - principal Long -> Optional con userId")
    void getCurrentUserId_principalLong_returnsUserId() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(42L, null, java.util.Collections.emptyList())
        );

        var result = provider.getCurrentUserId();

        assertThat(result).hasValue(42L);
    }

    @Test
    @DisplayName("getCurrentUserId - principal no Long -> empty")
    void getCurrentUserId_principalNotLong_returnsEmpty() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("username", null, java.util.Collections.emptyList())
        );

        var result = provider.getCurrentUserId();

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("getCurrentUserId - principal null -> empty")
    void getCurrentUserId_principalNull_returnsEmpty() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(null, null, java.util.Collections.emptyList())
        );

        var result = provider.getCurrentUserId();

        assertThat(result).isEmpty();
    }
}
