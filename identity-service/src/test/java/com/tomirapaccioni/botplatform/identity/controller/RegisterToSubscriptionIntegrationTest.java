package com.tomirapaccioni.botplatform.identity.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.identity.application.dto.RegisterRequestDTO;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.NotificationServiceClient;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.SubscriptionServiceClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integración: flujo registro → on-user-registered → suscripción creada (y email de verificación).
 * Ver GUIA_IMPLEMENTACION_CHECKLIST 0.2.4.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Registro a suscripción inicial")
class RegisterToSubscriptionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SubscriptionServiceClient subscriptionClient;

    @MockitoBean
    private NotificationServiceClient notificationClient;

    @Test
    @DisplayName("Given registro válido, when on-user-registered con JWT, then subscription y email invocados")
    void register_thenOnUserRegistered_createsSubscriptionAndSendsVerificationEmail() throws Exception {
        when(subscriptionClient.isConfigured()).thenReturn(true);
        when(notificationClient.isConfigured()).thenReturn(true);

        RegisterRequestDTO registerRequest = new RegisterRequestDTO();
        registerRequest.setEmail("flowuser@test.com");
        registerRequest.setPassword("password123");
        registerRequest.setName("Flow User");

        ResultActions registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").exists())
                .andExpect(jsonPath("$.token").exists())
                .andExpect(jsonPath("$.email").value("flowuser@test.com"))
                .andExpect(jsonPath("$.verificationToken").exists());

        String responseBody = registerResult.andReturn().getResponse().getContentAsString();
        var tree = objectMapper.readTree(responseBody);
        String token = tree.get("token").asText();
        Long userId = tree.get("userId").asLong();
        String email = tree.get("email").asText();
        String name = tree.get("name").asText();
        String verificationToken = tree.get("verificationToken").asText();

        mockMvc.perform(post("/api/internal/on-user-registered")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + token)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", userId,
                                "email", email,
                                "name", name,
                                "verificationToken", verificationToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        verify(subscriptionClient).createInitialSubscription(eq(userId));
        verify(notificationClient).sendVerificationEmail(eq(email), eq(name), any());
    }
}
