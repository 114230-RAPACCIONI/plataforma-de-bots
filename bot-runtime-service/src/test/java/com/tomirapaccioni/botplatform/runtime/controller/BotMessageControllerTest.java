package com.tomirapaccioni.botplatform.runtime.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.orchestrator.BotOrchestrator;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BotMessageController.class)
@ActiveProfiles("test")
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc(addFilters = false)
@DisplayName("BotMessageController")
class BotMessageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BotOrchestrator botOrchestrator;

    @MockitoBean
    private SecurityContextProvider securityContextProvider;

    @Test
    @DisplayName("POST /api/bot/message sin usuario retorna 401")
    void processMessage_sinUsuario_retorna401() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(null);

        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .message("Hola")
                .build();

        mockMvc.perform(post("/api/bot/message")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        verify(botOrchestrator, never()).processMessage(any());
    }

    @Test
    @DisplayName("POST /api/bot/message con usuario y respuesta exitosa retorna 200")
    void processMessage_exito_retorna200() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
        BotResponseDTO successResponse = BotResponseDTO.builder()
                .success(true)
                .message("Hola")
                .sessionId("session-1")
                .timestamp(LocalDateTime.now())
                .build();
        when(botOrchestrator.processMessage(any())).thenReturn(successResponse);

        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .message("Hola")
                .build();

        mockMvc.perform(post("/api/bot/message")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Hola"));
    }

    @Test
    @DisplayName("POST /api/bot/message con respuesta de error retorna 400")
    void processMessage_errorNegocio_retorna400() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
        BotResponseDTO errorResponse = BotResponseDTO.builder()
                .success(false)
                .errorCode("BOT_NOT_FOUND")
                .errorMessage("Bot no disponible")
                .timestamp(LocalDateTime.now())
                .build();
        when(botOrchestrator.processMessage(any())).thenReturn(errorResponse);

        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .message("Hola")
                .build();

        mockMvc.perform(post("/api/bot/message")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("BOT_NOT_FOUND"));
    }

    @Test
    @DisplayName("POST /api/bot/message con datos inválidos retorna 400")
    void processMessage_datosInvalidos_retorna400() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(1L);

        // Request sin message (obligatorio)
        String invalidJson = "{\"botId\":\"bot-1\",\"userId\":\"user-1\"}";

        mockMvc.perform(post("/api/bot/message")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/bot/message cuando orquestador lanza excepción retorna 500")
    void processMessage_excepcion_retorna500() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
        when(botOrchestrator.processMessage(any())).thenThrow(new RuntimeException("Error interno"));

        BotRequestDTO request = BotRequestDTO.builder()
                .botId("bot-1")
                .userId("user-1")
                .message("Hola")
                .build();

        mockMvc.perform(post("/api/bot/message")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_SERVER_ERROR"));
    }

    @Test
    @DisplayName("GET /api/bot/health retorna 200")
    void health_retorna200() throws Exception {
        mockMvc.perform(get("/api/bot/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("bot-runtime-service"));
    }
}
