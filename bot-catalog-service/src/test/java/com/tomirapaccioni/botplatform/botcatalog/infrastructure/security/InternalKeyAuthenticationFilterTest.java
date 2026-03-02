package com.tomirapaccioni.botplatform.botcatalog.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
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
        filter = new InternalKeyAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "internalKey", VALID_KEY);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        filterChain = mock(FilterChain.class);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("doFilterInternal - ruta interna sin key retorna 401")
    void doFilterInternal_internalPathNoKey_returns401() throws ServletException, IOException {
        request.setRequestURI("/api/internal/bots/my-bot");

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("X-Internal-Key");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("doFilterInternal - ruta interna con key incorrecta retorna 401")
    void doFilterInternal_internalPathWrongKey_returns401() throws ServletException, IOException {
        request.setRequestURI("/api/internal/bots/my-bot");
        request.addHeader("X-Internal-Key", "wrong-key");

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isEqualTo(401);
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("doFilterInternal - ruta interna con key válida y userId establece auth")
    void doFilterInternal_internalPathValidKeyWithUserId_setsAuth() throws ServletException, IOException {
        request.setRequestURI("/api/internal/bots/my-bot");
        request.addHeader("X-Internal-Key", VALID_KEY);
        request.addHeader("X-User-Id", "42");

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(42L);
        verify(filterChain).doFilter(same(request), same(response));
    }

    @Test
    @DisplayName("doFilterInternal - key válida sin userId establece auth internal")
    void doFilterInternal_validKeyNoUserId_setsInternalAuth() throws ServletException, IOException {
        request.setRequestURI("/api/internal/bots/my-bot");
        request.addHeader("X-Internal-Key", VALID_KEY);

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo("internal");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("doFilterInternal - userId inválido no establece auth (NumberFormatException ignorada)")
    void doFilterInternal_invalidUserId_noAuth() throws ServletException, IOException {
        request.setRequestURI("/api/internal/bots/my-bot");
        request.addHeader("X-Internal-Key", VALID_KEY);
        request.addHeader("X-User-Id", "not-a-number");

        filter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("doFilterInternal - ruta no interna con key inválida continúa chain")
    void doFilterInternal_nonInternalPath_continuesChain() throws ServletException, IOException {
        request.setRequestURI("/api/user/bots");
        request.addHeader("X-Internal-Key", "wrong-key");

        filter.doFilter(request, response, filterChain);

        assertThat(response.getStatus()).isNotEqualTo(401);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("doFilterInternal - internalKey vacío no rechaza")
    void doFilterInternal_emptyInternalKey_acceptsAnyKey() throws ServletException, IOException {
        ReflectionTestUtils.setField(filter, "internalKey", "");
        request.setRequestURI("/api/internal/bots/my-bot");
        request.addHeader("X-Internal-Key", "any-key");

        filter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("doFilterInternal - auth ya establecida continúa sin revalidar")
    void doFilterInternal_authAlreadySet_continuesChain() throws ServletException, IOException {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));
        request.setRequestURI("/api/internal/bots/my-bot");

        filter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }
}
