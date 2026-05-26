package com.tomirapaccioni.botplatform.payment.controller;

import com.tomirapaccioni.botplatform.payment.PaymentServiceApplication;
import com.tomirapaccioni.botplatform.payment.application.dto.CreatePreferenceResult;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.payment.application.service.PaymentApplicationService;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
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
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = PaymentServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("PaymentController")
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PaymentApplicationService paymentService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthenticatedUser(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, Collections.emptyList()));
    }

    @Test
    @DisplayName("createPreference - no user returns 401")
    void createPreference_noUser_returns401() throws Exception {
        mockMvc.perform(post("/api/payments/create-preference")
                        .param("plan", "STARTER")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("No autorizado"));
        verifyNoInteractions(paymentService);
    }

    @Test
    @DisplayName("createPreference - MP not configured returns 503")
    void createPreference_mpNotConfigured_returns503() throws Exception {
        setAuthenticatedUser(1L);
        when(paymentService.isConfigured()).thenReturn(false);

        mockMvc.perform(post("/api/payments/create-preference")
                        .param("plan", "STARTER")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("payment_not_configured"));
    }

    @Test
    @DisplayName("createPreference - valid request returns 200")
    void createPreference_validRequest_returns200() throws Exception {
        setAuthenticatedUser(1L);
        when(paymentService.isConfigured()).thenReturn(true);
        when(paymentService.createPreference(eq(1L), eq(SubscriptionPlan.STARTER), any(), any()))
                .thenReturn(CreatePreferenceResult.builder()
                        .preferenceUrl("https://mp.init/point")
                        .plan("STARTER")
                        .amount("29.00")
                        .currency("ARS")
                        .build());

        mockMvc.perform(post("/api/payments/create-preference")
                        .param("plan", "STARTER")
                        .header("Authorization", "Bearer token")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preference_url").value("https://mp.init/point"))
                .andExpect(jsonPath("$.plan").value("STARTER"))
                .andExpect(jsonPath("$.amount").value("29.00"))
                .andExpect(jsonPath("$.currency").value("ARS"));
    }

    @Test
    @DisplayName("createPreference - IllegalArgumentException returns 400")
    void createPreference_illegalArgument_returns400() throws Exception {
        setAuthenticatedUser(1L);
        when(paymentService.isConfigured()).thenReturn(true);
        when(paymentService.createPreference(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("El plan FREE no requiere pago"));

        mockMvc.perform(post("/api/payments/create-preference")
                        .param("plan", "FREE")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("El plan FREE no requiere pago"));
    }

    @Test
    @DisplayName("webhook - valid returns 200")
    void webhook_valid_returns200() throws Exception {
        when(paymentService.processWebhook(any(), any(), any()))
                .thenReturn(Map.of("status", "ok", "message", "Webhook procesado"));

        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"payment\",\"data\":{\"id\":\"123\"}}")
                        .header("x-signature", "sig")
                        .header("x-request-id", "req-id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    @DisplayName("webhook - invalid returns 401")
    void webhook_invalid_returns401() throws Exception {
        when(paymentService.processWebhook(any(), any(), any()))
                .thenReturn(Map.of("status", "error", "message", "Invalid webhook signature"));

        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"payment\"}")
                        .header("x-signature", "invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value("error"));
    }

    @Test
    @DisplayName("callback - returns 200")
    void callback_returns200() throws Exception {
        mockMvc.perform(get("/api/payments/callback")
                        .param("status", "approved")
                        .param("preapproval_id", "pre123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.message").value("Procesado correctamente"));

        verify(paymentService).processCallback("pre123", null);
    }

    @Test
    @DisplayName("getStatus - payment found returns 200")
    void getStatus_paymentFound_returns200() throws Exception {
        setAuthenticatedUser(1L);
        when(paymentService.getPaymentStatus("pay1", 1L)).thenReturn(
                TransactionDTO.builder()
                        .transactionId("pay1")
                        .status("COMPLETED")
                        .amount(29.0)
                        .currency("ARS")
                        .build());

        mockMvc.perform(get("/api/payments/status/pay1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactionId").value("pay1"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    @DisplayName("getStatus - payment not found returns 404")
    void getStatus_paymentNotFound_returns404() throws Exception {
        setAuthenticatedUser(1L);
        when(paymentService.getPaymentStatus("pay999", 1L)).thenReturn(null);

        mockMvc.perform(get("/api/payments/status/pay999"))
                .andExpect(status().isNotFound());
    }
}
