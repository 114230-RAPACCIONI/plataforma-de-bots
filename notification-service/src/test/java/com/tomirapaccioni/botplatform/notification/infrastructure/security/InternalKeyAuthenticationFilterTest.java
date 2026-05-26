package com.tomirapaccioni.botplatform.notification.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("InternalKeyAuthenticationFilter")
class InternalKeyAuthenticationFilterTest {

    private static final String VALID_KEY = "test-internal-key";

    private InternalKeyAuthenticationFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        filter = new InternalKeyAuthenticationFilter(VALID_KEY, false);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        filterChain = mock(FilterChain.class);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("doFilterInternal - sin key retorna 401")
    void doFilterInternal_noKey_returns401() throws ServletException, IOException {
        request.setRequestURI("/api/notifications/verification");

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("X-Internal-Key");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("doFilterInternal - key incorrecta retorna 401")
    void doFilterInternal_wrongKey_returns401() throws ServletException, IOException {
        request.setRequestURI("/api/notifications/verification");
        request.addHeader("X-Internal-Key", "wrong-key");

        filter.doFilterInternal(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("doFilterInternal - key válida establece auth y continúa")
    void doFilterInternal_validKey_setsAuthAndContinues() throws ServletException, IOException {
        request.setRequestURI("/api/notifications/verification");
        request.addHeader("X-Internal-Key", VALID_KEY);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo("internal");
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .anyMatch(a -> "ROLE_SERVICE".equals(a.getAuthority()));
        verify(filterChain).doFilter(same(request), same(response));
    }

    @Test
    @DisplayName("doFilterInternal - expectedKey vacío acepta cualquier request")
    void doFilterInternal_emptyKey_acceptsAnyRequest() throws ServletException, IOException {
        filter = new InternalKeyAuthenticationFilter("", false);
        request.setRequestURI("/api/notifications/verification");
        request.addHeader("X-Internal-Key", "any-key");

        filter.doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("doFilterInternal - expectedKey null trata como vacío")
    void doFilterInternal_nullKey_acceptsAnyRequest() throws ServletException, IOException {
        filter = new InternalKeyAuthenticationFilter(null, false);
        request.setRequestURI("/api/notifications/verification");

        filter.doFilterInternal(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("doFilterInternal - auth ya establecida continúa sin revalidar")
    void doFilterInternal_authAlreadySet_continuesChain() throws ServletException, IOException {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("internal", null,
                        Collections.singletonList(new SimpleGrantedAuthority("ROLE_SERVICE"))));
        request.setRequestURI("/api/notifications/verification");

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }
}
