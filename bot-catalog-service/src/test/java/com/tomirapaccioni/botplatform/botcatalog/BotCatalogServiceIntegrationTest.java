package com.tomirapaccioni.botplatform.botcatalog;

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

@SpringBootTest(classes = BotCatalogServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("BotCatalogService Integration")
class BotCatalogServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("GET /api/user/bots sin auth retorna 401")
    void getBots_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/user/bots"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/user/bots con auth retorna 200")
    void getBots_withAuth_returns200() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(1L, null, Collections.emptyList()));

        mockMvc.perform(get("/api/user/bots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    @DisplayName("GET /api/internal/bots/{id} sin key retorna 401 cuando configurado")
    void getBotInternal_withoutKey_returns401() throws Exception {
        mockMvc.perform(get("/api/internal/bots/my-bot"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/internal/bots/{id} con key válida retorna 404 (bot no existe)")
    void getBotInternal_withValidKey_returns404() throws Exception {
        mockMvc.perform(get("/api/internal/bots/non-existent-bot")
                        .header("X-Internal-Key", "test-internal-key"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Actuator health accesible")
    void actuatorHealth_accessible() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Swagger UI accesible")
    void swagger_accessible() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
