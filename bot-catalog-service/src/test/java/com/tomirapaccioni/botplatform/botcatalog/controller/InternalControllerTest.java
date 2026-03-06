package com.tomirapaccioni.botplatform.botcatalog.controller;

import com.tomirapaccioni.botplatform.botcatalog.BotCatalogServiceApplication;
import com.tomirapaccioni.botplatform.botcatalog.application.service.BotCatalogApplicationService;
import com.tomirapaccioni.botplatform.botcatalog.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = BotCatalogServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("InternalController")
class InternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InternalKeyValidator internalKeyValidator;

    @MockitoBean
    private BotCatalogApplicationService botCatalogService;

    private static final String BOT_ID = "my-bot";
    private static final String VALID_KEY = "test-internal-key";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(internalKeyValidator, "internalKey", VALID_KEY);
    }

    @Test
    @DisplayName("getBot - sin key válida retorna 401")
    void getBot_invalidKey_returns401() throws Exception {
        mockMvc.perform(get("/api/internal/bots/" + BOT_ID)
                        .header("X-Internal-Key", "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Missing or invalid X-Internal-Key"));
        verifyNoInteractions(botCatalogService);
    }

    @Test
    @DisplayName("getBot - con key válida retorna bot")
    void getBot_validKey_returnsBot() throws Exception {
        Bot bot = Bot.builder().id(BOT_ID).name("Bot").type(BotType.GENERAL).active(true).build();
        when(botCatalogService.getBotById(BOT_ID)).thenReturn(Optional.of(bot));

        mockMvc.perform(get("/api/internal/bots/" + BOT_ID)
                        .header("X-Internal-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(BOT_ID));
    }

    @Test
    @DisplayName("getBot - no encontrado retorna 404")
    void getBot_notFound_returns404() throws Exception {
        when(botCatalogService.getBotById(BOT_ID)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/internal/bots/" + BOT_ID)
                        .header("X-Internal-Key", VALID_KEY))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("isBotActive - retorna active")
    void isBotActive_returnsActive() throws Exception {
        when(botCatalogService.isBotActive(BOT_ID)).thenReturn(true);

        mockMvc.perform(get("/api/internal/bots/" + BOT_ID + "/active")
                        .header("X-Internal-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @DisplayName("getBotConfig - retorna config")
    void getBotConfig_returnsConfig() throws Exception {
        BotConfig config = BotConfig.builder().model("gpt-4").build();
        when(botCatalogService.getBotConfig(BOT_ID)).thenReturn(Optional.of(config));

        mockMvc.perform(get("/api/internal/bots/" + BOT_ID + "/config")
                        .header("X-Internal-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.model").value("gpt-4"));
    }

    @Test
    @DisplayName("getBotsByUserId - retorna lista")
    void getBotsByUserId_returnsList() throws Exception {
        Bot bot = Bot.builder().id(BOT_ID).name("Bot").type(BotType.GENERAL).active(true).userId(1L).build();
        when(botCatalogService.getBotsByUserId(1L)).thenReturn(List.of(bot));

        mockMvc.perform(get("/api/internal/bots/by-user/1")
                        .header("X-Internal-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(BOT_ID));
    }
}
