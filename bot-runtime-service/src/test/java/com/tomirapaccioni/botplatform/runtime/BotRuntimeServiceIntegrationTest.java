package com.tomirapaccioni.botplatform.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Test de integración para endpoints críticos.
 * Usa contexto Spring completo con H2 en memoria.
 */
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("Integración - Bot Runtime Service")
class BotRuntimeServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SecurityContextProvider securityContextProvider;

    @Test
    @DisplayName("GET /api/bot/health responde correctamente")
    void health_retorna200() throws Exception {
        mockMvc.perform(get("/api/bot/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("bot-runtime-service"));
    }

    @Test
    @DisplayName("POST /api/bot/message con usuario autenticado retorna respuesta estructurada")
    void processMessage_conUsuario_retornaRespuesta() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .message("Hola")
                .sessionId("session-test-1")
                .build();

        // Los clients externos (bot-catalog, subscription) no están disponibles en test,
        // el orquestador retornará error de negocio (BOT_NOT_FOUND, SUBSCRIPTION_REQUIRED, etc.)
        mockMvc.perform(post("/api/bot/message")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
