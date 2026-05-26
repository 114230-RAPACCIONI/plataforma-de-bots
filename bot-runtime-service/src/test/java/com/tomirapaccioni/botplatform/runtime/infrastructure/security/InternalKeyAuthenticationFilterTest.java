package com.tomirapaccioni.botplatform.runtime.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("InternalKeyAuthenticationFilter")
class InternalKeyAuthenticationFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    @Mock
    private Environment environment;

    private InternalKeyAuthenticationFilter filter;

    @BeforeEach
    void setUp() throws Exception {
        when(environment.getActiveProfiles()).thenReturn(new String[]{});
        filter = new InternalKeyAuthenticationFilter(environment);
        ReflectionTestUtils.setField(filter, "internalKey", "secret-key");
        Mockito.lenient().when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("deja pasar cuando URI no es bot ni internal")
    void doFilter_uriNoProtegida_dejaPasar() throws Exception {
        when(request.getRequestURI()).thenReturn("/actuator/health");
        when(request.getHeader("X-Internal-Key")).thenReturn(null);

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        verify(response, never()).setStatus(anyInt());
    }

    @Test
    @DisplayName("retorna 401 cuando path es /api/bot/message y key inválida")
    void doFilter_botMessageKeyInvalida_retorna401() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/bot/message");
        when(request.getHeader("X-Internal-Key")).thenReturn("wrong-key");
        StringWriter writer = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(writer));

        filter.doFilterInternal(request, response, filterChain);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(filterChain, never()).doFilter(request, response);
        assertThat(writer.toString()).contains("UNAUTHORIZED");
    }

    @Test
    @DisplayName("establece autenticación cuando key y X-User-Id válidos")
    void doFilter_keyYUserIdValidos_estableceAuth() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/bot/message");
        when(request.getHeader("X-Internal-Key")).thenReturn("secret-key");
        when(request.getHeader("X-User-Id")).thenReturn("123");
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(request.getSession(anyBoolean())).thenReturn(null);

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(123L);
    }

    @Test
    @DisplayName("no establece auth cuando X-User-Id no es número")
    void doFilter_userIdNoNumerico_noEstableceAuth() throws Exception {
        when(request.getRequestURI()).thenReturn("/api/bot/message");
        when(request.getHeader("X-Internal-Key")).thenReturn("secret-key");
        when(request.getHeader("X-User-Id")).thenReturn("abc");

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("internal key vacía no exige key en request")
    void doFilter_internalKeyVacia_noExigeKey() throws Exception {
        ReflectionTestUtils.setField(filter, "internalKey", "");
        when(request.getRequestURI()).thenReturn("/api/bot/message");
        when(request.getHeader("X-Internal-Key")).thenReturn(null);
        when(request.getHeader("X-User-Id")).thenReturn("1");

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }
}
