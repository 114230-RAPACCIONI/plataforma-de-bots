package com.tomirapaccioni.botplatform.runtime.controller;

import com.tomirapaccioni.botplatform.runtime.application.dto.BotRequestDTO;
import com.tomirapaccioni.botplatform.runtime.application.dto.BotResponseDTO;
import com.tomirapaccioni.botplatform.runtime.application.orchestrator.BotOrchestrator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ChannelMessageController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("ChannelMessageController")
class ChannelMessageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BotOrchestrator botOrchestrator;

    @Test
    @DisplayName("processChannelMessage - userId inválido retorna 400")
    void processChannelMessage_invalidUserId_returns400() throws Exception {
        String body = """
                {"botId":"b1","userId":"invalid","message":"Hola"}
                """;

        mockMvc.perform(post("/api/internal/bot/process-channel-message")
                        .header("X-Internal-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_USER_ID"));
        // Nota: requiere que SecurityConfig permita el endpoint; en test puede usar mock
    }

    @Test
    @DisplayName("processChannelMessage - válido procesa y retorna 200")
    void processChannelMessage_valid_returns200() throws Exception {
        BotResponseDTO response = BotResponseDTO.builder()
                .success(true)
                .message("Respuesta del bot")
                .sessionId("s1")
                .build();
        when(botOrchestrator.processMessage(any(BotRequestDTO.class))).thenReturn(response);

        String body = """
                {"botId":"b1","userId":"1","message":"Hola","sessionId":"s1"}
                """;

        mockMvc.perform(post("/api/internal/bot/process-channel-message")
                        .header("X-Internal-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Respuesta del bot"));
    }
}
