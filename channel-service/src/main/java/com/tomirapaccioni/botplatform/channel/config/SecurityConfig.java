package com.tomirapaccioni.botplatform.channel.config;

import com.tomirapaccioni.botplatform.channel.infrastructure.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Seguridad del channel-service.
 * <ul>
 *   <li>/api/channels/webhooks/&#42;&#42;: publicos (firmados por Telegram/Meta y validados HMAC en el controller).</li>
 *   <li>/api/channels/web-chat/&#42;&#42;: publicos (widget embebido en sitios).</li>
 *   <li>/api/channels/connections/&#42;&#42;: REQUIEREN JWT del usuario duenio.</li>
 *   <li>/actuator/&#42;&#42;: publico para healthchecks.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public AuthenticationEntryPoint channelAuthenticationEntryPoint() {
        return (request, response, authException) ->
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Authentication required");
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationEntryPoint entryPoint) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(entryPoint))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/channels/webhooks/**").permitAll()
                        .requestMatchers("/api/channels/web-chat/**").permitAll()
                        .requestMatchers("/actuator/**", "/health").permitAll()
                        // Toda gestion de conexiones requiere JWT
                        .requestMatchers("/api/channels/connections/**").authenticated()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
