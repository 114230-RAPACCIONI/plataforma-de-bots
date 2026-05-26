package com.tomirapaccioni.botplatform.automation.controller;

import com.tomirapaccioni.botplatform.automation.AutomationServiceApplication;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AutomationServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("AutomationController integration")
class AutomationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Value("${jwt.secret:test-secret-key-for-jwt-token-generation-at-least-256-bits}")
    private String jwtSecret;

    @Test
    @DisplayName("GET /rules sin JWT retorna 403")
    void listRules_withoutAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/automation/rules"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /rules con JWT válido retorna 200 y array")
    void listRules_withValidJwt_returns200() throws Exception {
        String token = buildValidToken(1L);
        mockMvc.perform(get("/api/automation/rules").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    private String buildValidToken(Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("test")
                .claim("userId", userId)
                .claim("type", "access")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(key)
                .compact();
    }
}
