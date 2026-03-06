package com.tomirapaccioni.botplatform.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.notification.application.dto.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = NotificationServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("NotificationServiceIntegrationTest")
class NotificationServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String INTERNAL_KEY = "test-internal-key";

    @Test
    @DisplayName("POST /verification sin X-Internal-Key retorna 401")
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
    @DisplayName("POST /verification con X-Internal-Key válida retorna 200")
    void sendVerification_withValidInternalKey_returns200() throws Exception {
        VerificationRequest req = new VerificationRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setVerificationUrl("https://app.com/verify");

        mockMvc.perform(post("/api/notifications/verification")
                        .header("X-Internal-Key", INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sent").exists())
                .andExpect(jsonPath("$.type").value("verification"));
    }

    @Test
    @DisplayName("POST /verification con body inválido retorna 400")
    void sendVerification_invalidBody_returns400() throws Exception {
        String invalidBody = "{\"to\":\"not-an-email\",\"name\":\"\",\"verificationUrl\":\"\"}";

        mockMvc.perform(post("/api/notifications/verification")
                        .header("X-Internal-Key", INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /welcome con X-Internal-Key válida retorna 200")
    void sendWelcome_withValidInternalKey_returns200() throws Exception {
        WelcomeRequest req = new WelcomeRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setDashboardUrl("https://app.com/dashboard");

        mockMvc.perform(post("/api/notifications/welcome")
                        .header("X-Internal-Key", INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("welcome"));
    }

    @Test
    @DisplayName("POST /message-limit con X-Internal-Key válida retorna 200")
    void sendMessageLimit_withValidInternalKey_returns200() throws Exception {
        MessageLimitRequest req = new MessageLimitRequest();
        req.setTo("user@test.com");
        req.setName("Test");
        req.setCurrentCount(90);
        req.setLimit(100);
        req.setUsagePercentage(90.0);

        mockMvc.perform(post("/api/notifications/message-limit")
                        .header("X-Internal-Key", INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("message-limit"));
    }
}
