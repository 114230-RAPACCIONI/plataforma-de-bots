package com.tomirapaccioni.botplatform.runtime.controller;

import com.tomirapaccioni.botplatform.runtime.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import com.tomirapaccioni.botplatform.runtime.application.service.MessageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InternalController.class)
@ActiveProfiles("test")
@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc(addFilters = false)
@DisplayName("InternalController")
class InternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private SecurityContextProvider securityContextProvider;

    @MockitoBean
    private com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher platformEventPublisher;

    @Test
    @DisplayName("GET /api/internal/conversations sin userId retorna 401")
    void getConversations_sinUserId_retorna401() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(get("/api/internal/conversations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("GET /api/internal/conversations con userId retorna lista")
    void getConversations_conUserId_retornaLista() throws Exception {
        when(securityContextProvider.getCurrentUserId()).thenReturn(1L);
        List<ConversationSummaryDTO> summaries = List.of(
                ConversationSummaryDTO.builder()
                        .sessionId("session-1")
                        .botId("bot-1")
                        .userId("1")
                        .messageCount(5)
                        .lastActivity(LocalDateTime.now())
                        .build()
        );
        when(messageService.getConversationSummariesByUserId("1")).thenReturn(summaries);

        mockMvc.perform(get("/api/internal/conversations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].sessionId").value("session-1"))
                .andExpect(jsonPath("$[0].botId").value("bot-1"))
                .andExpect(jsonPath("$[0].messageCount").value(5));
    }
}
