package com.tomirapaccioni.botplatform.apikey.controller;

import com.tomirapaccioni.botplatform.apikey.ApiKeyServiceApplication;
import com.tomirapaccioni.botplatform.apikey.application.dto.ValidateApiKeyResponseDTO;
import com.tomirapaccioni.botplatform.apikey.application.service.ApiKeyApplicationService;
import com.tomirapaccioni.botplatform.apikey.config.InternalKeyValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = ApiKeyServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@TestPropertySource(properties = "app.internal.key=secret-internal-key")
@DisplayName("InternalController")
class InternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyApplicationService service;

    @MockitoBean
    private InternalKeyValidator internalKeyValidator;

    @Test
    @DisplayName("validateApiKey - clave interna inválida retorna 401")
    void validateApiKey_invalidInternalKey_returns401() throws Exception {
        when(internalKeyValidator.isValid("wrong-key")).thenReturn(false);

        mockMvc.perform(post("/api/internal/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"apiKey\":\"bp_abc123\"}")
                        .header("X-Internal-Key", "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid or missing X-Internal-Key"));
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("validateApiKey - apiKey faltante retorna 400")
    void validateApiKey_missingApiKey_returns400() throws Exception {
        when(internalKeyValidator.isValid("secret-internal-key")).thenReturn(true);

        mockMvc.perform(post("/api/internal/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .header("X-Internal-Key", "secret-internal-key"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("apiKey required"));
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("validateApiKey - apiKey vacía retorna 400")
    void validateApiKey_blankApiKey_returns400() throws Exception {
        when(internalKeyValidator.isValid(anyString())).thenReturn(true);

        mockMvc.perform(post("/api/internal/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"apiKey\":\"   \"}")
                        .header("X-Internal-Key", "secret-internal-key"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("validateApiKey - key válida retorna 200")
    void validateApiKey_validKey_returns200() throws Exception {
        when(internalKeyValidator.isValid("secret-internal-key")).thenReturn(true);
        ValidateApiKeyResponseDTO response = ValidateApiKeyResponseDTO.builder()
                .userId(1L)
                .botId("bot-1")
                .keyId(10L)
                .build();
        when(service.validateApiKey("bp_valid")).thenReturn(Optional.of(response));

        mockMvc.perform(post("/api/internal/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"apiKey\":\"bp_valid\"}")
                        .header("X-Internal-Key", "secret-internal-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.botId").value("bot-1"))
                .andExpect(jsonPath("$.keyId").value(10));
    }

    @Test
    @DisplayName("validateApiKey - key inválida retorna 404")
    void validateApiKey_invalidKey_returns404() throws Exception {
        when(internalKeyValidator.isValid("secret-internal-key")).thenReturn(true);
        when(service.validateApiKey("bp_invalid")).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/internal/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"apiKey\":\"bp_invalid\"}")
                        .header("X-Internal-Key", "secret-internal-key"))
                .andExpect(status().isNotFound());
    }

}
