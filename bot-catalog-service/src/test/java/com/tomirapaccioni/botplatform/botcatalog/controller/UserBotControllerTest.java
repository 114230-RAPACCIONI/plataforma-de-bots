package com.tomirapaccioni.botplatform.botcatalog.controller;

import com.tomirapaccioni.botplatform.botcatalog.BotCatalogServiceApplication;
import com.tomirapaccioni.botplatform.botcatalog.application.service.BotCatalogApplicationService;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersionStatus;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.security.CurrentUserProvider;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = BotCatalogServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("UserBotController")
class UserBotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BotCatalogApplicationService botCatalogService;

    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    private static final Long USER_ID = 1L;
    private static final String BOT_ID = "my-bot";

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthenticatedUser(Long userId) {
        when(currentUserProvider.getCurrentUserId()).thenReturn(userId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList()));
    }

    @Test
    @DisplayName("getMyBots - sin usuario retorna 401")
    void getMyBots_noUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(get("/api/user/bots"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(botCatalogService);
    }

    @Test
    @DisplayName("getMyBots - con usuario retorna lista")
    void getMyBots_withUser_returnsList() throws Exception {
        setAuthenticatedUser(USER_ID);
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botCatalogService.getBotsByUserId(eq(USER_ID), isNull())).thenReturn(List.of(bot));

        mockMvc.perform(get("/api/user/bots"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(BOT_ID))
                .andExpect(jsonPath("$[0].name").value("My Bot"));
    }

    @Test
    @DisplayName("getMyBot - sin usuario retorna 401")
    void getMyBot_noUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(get("/api/user/bots/" + BOT_ID))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("getMyBot - encontrado retorna 200")
    void getMyBot_found_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botCatalogService.getBotByIdAndUserId(BOT_ID, USER_ID)).thenReturn(Optional.of(bot));

        mockMvc.perform(get("/api/user/bots/" + BOT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(BOT_ID));
    }

    @Test
    @DisplayName("getMyBot - no encontrado retorna 404")
    void getMyBot_notFound_returns404() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(botCatalogService.getBotByIdAndUserId(BOT_ID, USER_ID)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/user/bots/" + BOT_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("createMyBot - sin usuario retorna 401")
    void createMyBot_noUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(post("/api/user/bots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"b1\",\"name\":\"Bot\",\"type\":\"GENERAL\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("createMyBot - válido retorna 201")
    void createMyBot_valid_returns201() throws Exception {
        setAuthenticatedUser(USER_ID);
        Bot bot = createBot("b1", USER_ID, null);
        when(botCatalogService.createBotForUser(eq(USER_ID), eq("b1"), eq("Bot"), eq(BotType.GENERAL), any(), any(), any(), any()))
                .thenReturn(bot);

        mockMvc.perform(post("/api/user/bots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"b1\",\"name\":\"Bot\",\"type\":\"GENERAL\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("b1"));
    }

    @Test
    @DisplayName("createMyBot - SecurityException retorna 403")
    void createMyBot_securityException_returns403() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(botCatalogService.createBotForUser(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new SecurityException("No tienes permiso"));

        mockMvc.perform(post("/api/user/bots")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":\"b1\",\"name\":\"Bot\",\"type\":\"GENERAL\",\"organizationId\":10}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("No tienes permiso"));
    }

    @Test
    @DisplayName("updateMyBot - SecurityException retorna 403")
    void updateMyBot_securityException_returns403() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(botCatalogService.updateBotForUser(eq(BOT_ID), eq(USER_ID), any(), any(), any(), any(), any()))
                .thenThrow(new SecurityException("No tienes permiso para realizar esta acción en este bot"));

        mockMvc.perform(put("/api/user/bots/" + BOT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("No tienes permiso para realizar esta acción en este bot"));
    }

    @Test
    @DisplayName("updateMyBot - válido retorna 200")
    void updateMyBot_valid_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botCatalogService.updateBotForUser(eq(BOT_ID), eq(USER_ID), any(), any(), any(), any(), any()))
                .thenReturn(Optional.of(bot));

        mockMvc.perform(put("/api/user/bots/" + BOT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Updated\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("deleteMyBot - SecurityException retorna 403")
    void deleteMyBot_securityException_returns403() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(botCatalogService.deleteBotForUser(BOT_ID, USER_ID))
                .thenThrow(new SecurityException("No tienes permiso para realizar esta acción en este bot"));

        mockMvc.perform(delete("/api/user/bots/" + BOT_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("No tienes permiso para realizar esta acción en este bot"));
    }

    @Test
    @DisplayName("deleteMyBot - eliminado retorna 200")
    void deleteMyBot_deleted_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(botCatalogService.deleteBotForUser(BOT_ID, USER_ID)).thenReturn(true);

        mockMvc.perform(delete("/api/user/bots/" + BOT_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Bot eliminado exitosamente"));
    }

    @Test
    @DisplayName("setMyBotActive - active null retorna 400")
    void setMyBotActive_nullActive_returns400() throws Exception {
        setAuthenticatedUser(USER_ID);

        mockMvc.perform(patch("/api/user/bots/" + BOT_ID + "/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El campo active es requerido"));
    }

    @Test
    @DisplayName("setMyBotActive - válido retorna 200")
    void setMyBotActive_valid_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botCatalogService.setBotActiveForUser(BOT_ID, USER_ID, true)).thenReturn(Optional.of(bot));

        mockMvc.perform(patch("/api/user/bots/" + BOT_ID + "/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("publishVersion - válido retorna 201")
    void publishVersion_valid_returns201() throws Exception {
        setAuthenticatedUser(USER_ID);
        BotVersion version = BotVersion.builder().id(1L).botId(BOT_ID).versionNumber(1).status(BotVersionStatus.PUBLISHED)
                .createdAt(LocalDateTime.now()).build();
        when(botCatalogService.publish(BOT_ID, USER_ID)).thenReturn(Optional.of(version));

        mockMvc.perform(post("/api/user/bots/" + BOT_ID + "/versions/publish"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.versionNumber").value(1));
    }

    @Test
    @DisplayName("listVersions - retorna lista")
    void listVersions_returnsList() throws Exception {
        setAuthenticatedUser(USER_ID);
        BotVersion v = BotVersion.builder().id(1L).botId(BOT_ID).versionNumber(1).status(BotVersionStatus.PUBLISHED).createdAt(LocalDateTime.now()).build();
        when(botCatalogService.listVersions(BOT_ID, USER_ID)).thenReturn(List.of(v));

        mockMvc.perform(get("/api/user/bots/" + BOT_ID + "/versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].versionNumber").value(1));
    }

    @Test
    @DisplayName("setPublishedVersion - versionId null retorna 400")
    void setPublishedVersion_nullVersionId_returns400() throws Exception {
        setAuthenticatedUser(USER_ID);

        mockMvc.perform(put("/api/user/bots/" + BOT_ID + "/versions/published")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("versionId es requerido"));
    }

    @Test
    @DisplayName("setPublishedVersion - válido retorna 200")
    void setPublishedVersion_valid_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(botCatalogService.setPublishedVersion(BOT_ID, 1L, USER_ID)).thenReturn(true);

        mockMvc.perform(put("/api/user/bots/" + BOT_ID + "/versions/published")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"versionId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Versión publicada actualizada"));
    }

    private Bot createBot(String id, Long userId, Long orgId) {
        return Bot.builder()
                .id(id)
                .name("My Bot")
                .type(BotType.GENERAL)
                .active(true)
                .userId(userId)
                .organizationId(orgId)
                .build();
    }
}
