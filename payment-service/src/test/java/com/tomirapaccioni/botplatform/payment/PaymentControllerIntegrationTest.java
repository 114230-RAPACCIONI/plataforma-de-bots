package com.tomirapaccioni.botplatform.payment;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.payment.infrastructure.identity.IdentityClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoWebhookValidator;
import com.tomirapaccioni.botplatform.payment.infrastructure.subscription.SubscriptionClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tests de integración para endpoints críticos.
 * Mockea clients externos (Identity, MercadoPago, Subscription) para no hacer llamadas reales.
 */
@SpringBootTest(classes = PaymentServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("PaymentController Integration")
class PaymentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IdentityClient identityClient;

    @MockitoBean
    private MercadoPagoClient mercadoPagoClient;

    @MockitoBean
    private SubscriptionClient subscriptionClient;

    @MockitoBean
    private MercadoPagoWebhookValidator webhookValidator;

    @Test
    @DisplayName("Webhook with valid payload returns 200")
    void webhook_validPayload_returns200() throws Exception {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus(any())).thenReturn(null);

        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"payment\",\"data\":{\"id\":\"pay123\"}}")
                        .header("x-signature", "ts=1,v1=abc")
                        .header("x-request-id", "req-1"))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("Callback returns 200")
    void callback_returns200() throws Exception {
        mockMvc.perform(get("/api/payments/callback")
                        .param("status", "approved")
                        .param("preapproval_id", "pre123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    @DisplayName("Create preference without auth returns 4xx")
    void createPreference_withoutAuth_returns4xx() throws Exception {
        mockMvc.perform(post("/api/payments/create-preference")
                        .param("plan", "STARTER")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Get status without auth returns 4xx")
    void getStatus_withoutAuth_returns4xx() throws Exception {
        mockMvc.perform(get("/api/payments/status/pay123"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Webhook subscription_preapproval calls subscription onPaymentApproved and returns 200")
    void webhook_subscriptionPreapproval_callsSubscriptionOnPaymentApproved() throws Exception {
        when(webhookValidator.validate(any(), any(), eq("pre123"))).thenReturn(true);
        when(mercadoPagoClient.getPreapprovalExternalReference(eq("pre123"))).thenReturn("user_1_plan_STARTER");
        when(subscriptionClient.onPaymentApproved(eq(1L), eq(SubscriptionPlan.STARTER), eq("pre123"))).thenReturn(true);

        mockMvc.perform(post("/api/payments/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"subscription_preapproval\",\"data\":{\"id\":\"pre123\"}}")
                        .header("x-signature", "ts=1,v1=abc")
                        .header("x-request-id", "req-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        verify(subscriptionClient).onPaymentApproved(eq(1L), eq(SubscriptionPlan.STARTER), eq("pre123"));
    }

    @Test
    @DisplayName("Internal admin status with valid key returns configured")
    void internalAdminStatus_withValidKey_returnsConfigured() throws Exception {
        when(mercadoPagoClient.isConfigured()).thenReturn(true);

        mockMvc.perform(get("/api/internal/admin/status")
                        .header("X-Internal-Key", "test-internal-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true));
    }

    @Test
    @DisplayName("Internal admin status with invalid key returns 401")
    void internalAdminStatus_withInvalidKey_returns401() throws Exception {
        mockMvc.perform(get("/api/internal/admin/status")
                        .header("X-Internal-Key", "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid or missing X-Internal-Key"));
    }

    @Test
    @DisplayName("Internal admin status without key returns 401")
    void internalAdminStatus_withoutKey_returns401() throws Exception {
        mockMvc.perform(get("/api/internal/admin/status"))
                .andExpect(status().isUnauthorized());
    }
}
