package com.tomirapaccioni.botplatform.crm.controller;

import com.tomirapaccioni.botplatform.crm.CrmServiceApplication;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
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

@SpringBootTest(classes = CrmServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrmControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Value("${jwt.secret:mySecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong}")
    private String jwtSecret;

    @Test
    void listContacts_withoutAuth_returns403() throws Exception {
        // Sin JWT, Spring Security responde 403 Forbidden (no llega al controller)
        mockMvc.perform(get("/api/crm/contacts"))
                .andExpect(status().isForbidden());
    }

    @Test
    void listContacts_withValidJwt_returns200() throws Exception {
        String token = buildValidToken(100L);
        mockMvc.perform(get("/api/crm/contacts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void listCustomFields_withValidJwt_returns200() throws Exception {
        String token = buildValidToken(100L);
        mockMvc.perform(get("/api/crm/custom-fields").header("Authorization", "Bearer " + token))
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
