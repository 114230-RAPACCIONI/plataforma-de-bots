package com.tomirapaccioni.botplatform.subscription.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

class InternalKeyAuthenticationFilterTest {

    private static final String VALID_KEY = "test-internal-key";

    private InternalKeyAuthenticationFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        filter = new InternalKeyAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "internalKey", VALID_KEY);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        filterChain = mock(FilterChain.class);
    }

    @Test
    void doFilterInternal_givenInternalPathAndMissingKey_returns401AndDoesNotChain() throws ServletException, IOException {
        // Given
        request.setRequestURI("/api/internal/create-initial");
        request.setMethod("POST");

        // When
        filter.doFilter(request, response, filterChain);

        // Then
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("X-Internal-Key");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void doFilterInternal_givenInternalPathAndInvalidKey_returns401AndDoesNotChain() throws ServletException, IOException {
        // Given
        request.setRequestURI("/api/internal/create-initial");
        request.addHeader("X-Internal-Key", "wrong-key");

        // When
        filter.doFilter(request, response, filterChain);

        // Then
        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void doFilterInternal_givenValidKeyAndUserId_setsAuthenticationAndChains() throws ServletException, IOException {
        // Given
        request.setRequestURI("/api/subscriptions/usage");
        request.addHeader("X-Internal-Key", VALID_KEY);
        request.addHeader("X-User-Id", "42");

        // When
        filter.doFilter(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(same(request), same(response));
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(42L);
    }

    @Test
    void doFilterInternal_givenValidKeyAndUserId_chainContinues() throws ServletException, IOException {
        // Given
        request.setRequestURI("/api/subscriptions/plans");
        request.addHeader("X-Internal-Key", VALID_KEY);
        request.addHeader("X-User-Id", "1");

        // When
        filter.doFilter(request, response, filterChain);

        // Then
        verify(filterChain).doFilter(request, response);
    }
}
