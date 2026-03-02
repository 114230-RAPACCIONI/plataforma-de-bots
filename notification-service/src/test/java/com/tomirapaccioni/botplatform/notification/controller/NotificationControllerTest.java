package com.tomirapaccioni.botplatform.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.notification.application.dto.*;
import com.tomirapaccioni.botplatform.notification.application.service.NotificationApplicationService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = {com.tomirapaccioni.botplatform.notification.NotificationServiceApplication.class})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("NotificationController")
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private NotificationApplicationService notificationApplicationService;

    @Test
    @DisplayName("POST /verification - sin X-Internal-Key retorna 401")
    void sendVerification_withoutInternalKey_returns401() throws Exception {
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        mockMvc.perform(post("/api/notifications/verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /verification - con X-Internal-Key y body válido retorna 200")
    void sendVerification_withInternalKey_returns200() throws Exception {
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        when(notificationApplicationService.sendVerification(any(VerificationRequest.class))).thenReturn(true);

        mockMvc.perform(post("/api/notifications/verification")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(true))
                .andExpect(jsonPath("$.type").value("verification"));
    }

    @Test
    @DisplayName("POST /verification - validación falla retorna 400")
    void sendVerification_invalidBody_returns400() throws Exception {
        String invalidBody = "{\"to\":\"\",\"name\":\"\",\"verificationUrl\":\"\"}";

        mockMvc.perform(post("/api/notifications/verification")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /password-reset - con X-Internal-Key retorna 200")
    void sendPasswordReset_withInternalKey_returns200() throws Exception {
        PasswordResetRequest req = new PasswordResetRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setResetUrl("https://app.com/reset");

        when(notificationApplicationService.sendPasswordReset(any(PasswordResetRequest.class))).thenReturn(true);

        mockMvc.perform(post("/api/notifications/password-reset")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").value(true))
                .andExpect(jsonPath("$.type").value("password-reset"));
    }

    @Test
    @DisplayName("POST /welcome - con X-Internal-Key retorna 200")
    void sendWelcome_withInternalKey_returns200() throws Exception {
        WelcomeRequest req = new WelcomeRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setDashboardUrl("https://app.com/dashboard");

        when(notificationApplicationService.sendWelcome(any(WelcomeRequest.class))).thenReturn(true);

        mockMvc.perform(post("/api/notifications/welcome")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("welcome"));
    }

    @Test
    @DisplayName("POST /subscription-activated - con X-Internal-Key retorna 200")
    void sendSubscriptionActivated_withInternalKey_returns200() throws Exception {
        SubscriptionActivatedRequest req = new SubscriptionActivatedRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setPlan("Pro");

        when(notificationApplicationService.sendSubscriptionActivated(any(SubscriptionActivatedRequest.class))).thenReturn(true);

        mockMvc.perform(post("/api/notifications/subscription-activated")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("subscription-activated"));
    }

    @Test
    @DisplayName("POST /payment-failed - con X-Internal-Key retorna 200")
    void sendPaymentFailed_withInternalKey_returns200() throws Exception {
        PaymentFailedRequest req = new PaymentFailedRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setPlan("Pro");

        when(notificationApplicationService.sendPaymentFailed(any(PaymentFailedRequest.class))).thenReturn(true);

        mockMvc.perform(post("/api/notifications/payment-failed")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("payment-failed"));
    }

    @Test
    @DisplayName("POST /message-limit - con X-Internal-Key retorna 200")
    void sendMessageLimit_withInternalKey_returns200() throws Exception {
        MessageLimitRequest req = new MessageLimitRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setCurrentCount(90);
        req.setLimit(100);
        req.setUsagePercentage(90.0);

        when(notificationApplicationService.sendMessageLimit(any(MessageLimitRequest.class))).thenReturn(true);

        mockMvc.perform(post("/api/notifications/message-limit")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("message-limit"));
    }
}
