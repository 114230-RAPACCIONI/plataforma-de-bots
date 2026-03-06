package com.tomirapaccioni.botplatform.apikey.controller;

import com.tomirapaccioni.botplatform.apikey.ApiKeyServiceApplication;
import com.tomirapaccioni.botplatform.apikey.application.dto.ApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.dto.CreateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.service.ApiKeyApplicationService;
import com.tomirapaccioni.botplatform.apikey.domain.ApiKey;
import com.tomirapaccioni.botplatform.apikey.infrastructure.security.CurrentUserProvider;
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

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = ApiKeyServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("ApiKeyController")
class ApiKeyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyApplicationService service;

    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    private static final Long USER_ID = 1L;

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
    @DisplayName("getMyApiKeys - sin usuario retorna 401")
    void getMyApiKeys_noUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(get("/api/user/api-keys"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("getMyApiKeys - con usuario retorna lista")
    void getMyApiKeys_withUser_returnsList() throws Exception {
        setAuthenticatedUser(USER_ID);
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).name("Key").active(true).build();
        when(service.getUserApiKeys(eq(USER_ID), isNull())).thenReturn(List.of(key));

        mockMvc.perform(get("/api/user/api-keys"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Key"));
    }

    @Test
    @DisplayName("getMyApiKey - sin usuario retorna 401")
    void getMyApiKey_noUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(get("/api/user/api-keys/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("getMyApiKey - encontrada retorna 200")
    void getMyApiKey_found_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).name("Key").build();
        when(service.getApiKeyById(1L, USER_ID)).thenReturn(Optional.of(key));

        mockMvc.perform(get("/api/user/api-keys/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Key"));
    }

    @Test
    @DisplayName("getMyApiKey - no encontrada retorna 404")
    void getMyApiKey_notFound_returns404() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(service.getApiKeyById(999L, USER_ID)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/user/api-keys/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("createApiKey - sin usuario retorna 401")
    void createApiKey_noUser_returns401() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(null);

        mockMvc.perform(post("/api/user/api-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"My Key\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("createApiKey - válido retorna 201")
    void createApiKey_valid_returns201() throws Exception {
        setAuthenticatedUser(USER_ID);
        CreateApiKeyResponseDTO response = CreateApiKeyResponseDTO.builder()
                .apiKey("bp_abc123")
                .keyId(1L)
                .name("My Key")
                .build();
        when(service.createApiKey(eq(USER_ID), isNull(), eq("My Key"), isNull())).thenReturn(response);

        mockMvc.perform(post("/api/user/api-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"My Key\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.apiKey").value("bp_abc123"))
                .andExpect(jsonPath("$.keyId").value(1))
                .andExpect(jsonPath("$.name").value("My Key"));
    }

    @Test
    @DisplayName("createApiKey - nombre vacío retorna 400 por validación")
    void createApiKey_blankName_returns400() throws Exception {
        setAuthenticatedUser(USER_ID);

        mockMvc.perform(post("/api/user/api-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("createApiKey - IllegalArgumentException retorna 400")
    void createApiKey_illegalArgument_returns400() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(service.createApiKey(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("El nombre de la API Key es requerido"));

        mockMvc.perform(post("/api/user/api-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Key\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El nombre de la API Key es requerido"));
    }

    @Test
    @DisplayName("createApiKey - SecurityException retorna 403")
    void createApiKey_securityException_returns403() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(service.createApiKey(any(), any(), any(), any()))
                .thenThrow(new SecurityException("No tienes permiso"));

        mockMvc.perform(post("/api/user/api-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Key\",\"organizationId\":10}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("No tienes permiso"));
    }

    @Test
    @DisplayName("deleteApiKey - eliminada retorna 200")
    void deleteApiKey_deleted_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(service.deleteApiKey(1L, USER_ID)).thenReturn(true);

        mockMvc.perform(delete("/api/user/api-keys/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("API Key eliminada exitosamente"));
    }

    @Test
    @DisplayName("deleteApiKey - no encontrada retorna 404")
    void deleteApiKey_notFound_returns404() throws Exception {
        setAuthenticatedUser(USER_ID);
        when(service.deleteApiKey(999L, USER_ID)).thenReturn(false);

        mockMvc.perform(delete("/api/user/api-keys/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("regenerateApiKey - válido retorna 200")
    void regenerateApiKey_valid_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        CreateApiKeyResponseDTO response = CreateApiKeyResponseDTO.builder()
                .apiKey("bp_new123")
                .keyId(1L)
                .name("Key")
                .build();
        when(service.regenerateApiKey(1L, USER_ID)).thenReturn(response);

        mockMvc.perform(post("/api/user/api-keys/1/regenerate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiKey").value("bp_new123"));
    }

    @Test
    @DisplayName("setApiKeyActive - active null retorna 400")
    void setApiKeyActive_nullActive_returns400() throws Exception {
        setAuthenticatedUser(USER_ID);

        mockMvc.perform(patch("/api/user/api-keys/1/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El campo 'active' es requerido"));
    }

    @Test
    @DisplayName("setApiKeyActive - válido retorna 200")
    void setApiKeyActive_valid_returns200() throws Exception {
        setAuthenticatedUser(USER_ID);
        ApiKey key = ApiKey.builder().id(1L).userId(USER_ID).active(false).build();
        when(service.setApiKeyActive(1L, USER_ID, true)).thenReturn(Optional.of(key));

        mockMvc.perform(patch("/api/user/api-keys/1/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk());
    }
}
