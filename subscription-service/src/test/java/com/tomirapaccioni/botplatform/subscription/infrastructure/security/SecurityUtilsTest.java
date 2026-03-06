package com.tomirapaccioni.botplatform.subscription.infrastructure.security;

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
    void getCurrentUserId_givenNoAuthentication_returnsNull() {
        // Given: context vacío
        SecurityContextHolder.clearContext();

        // When
        Long result = SecurityUtils.getCurrentUserId();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getCurrentUserId_givenPrincipalNull_returnsNull() {
        // Given: auth con principal null
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(null, null, Collections.emptyList()));

        // When
        Long result = SecurityUtils.getCurrentUserId();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getCurrentUserId_givenPrincipalNotLong_returnsNull() {
        // Given: principal es String
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", null, Collections.emptyList()));

        // When
        Long result = SecurityUtils.getCurrentUserId();

        // Then
        assertThat(result).isNull();
    }

    @Test
    void getCurrentUserId_givenPrincipalLong_returnsUserId() {
        // Given: principal es Long (userId)
        Long userId = 42L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList()));

        // When
        Long result = SecurityUtils.getCurrentUserId();

        // Then
        assertThat(result).isEqualTo(42L);
    }
}
