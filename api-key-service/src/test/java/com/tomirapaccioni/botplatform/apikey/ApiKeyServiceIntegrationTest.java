package com.tomirapaccioni.botplatform.apikey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = ApiKeyServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("ApiKeyService Integration")
class ApiKeyServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("GET /api/user/api-keys sin auth retorna 401")
    void getApiKeys_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/user/api-keys"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/user/api-keys con JWT válido retorna 200")
    void getApiKeys_withValidJwt_returns200() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        mockMvc.perform(get("/api/user/api-keys")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/internal/validate sin internal key retorna 401 cuando está configurado")
    void validate_withoutInternalKey_returns401() throws Exception {
        mockMvc.perform(post("/api/internal/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"apiKey\":\"bp_test\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Actuator health accesible")
    void actuatorHealth_accessible() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
