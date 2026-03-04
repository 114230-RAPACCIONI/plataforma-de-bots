package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.WebhookServiceApplication;
import com.tomirapaccioni.botplatform.webhook.config.InternalKeyValidator;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.service.InternalWebhookDispatchRequest;
import com.tomirapaccioni.botplatform.webhook.service.InternalWebhookDispatchRequestParser;
import com.tomirapaccioni.botplatform.webhook.service.WebhookDeliveryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = WebhookServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("InternalController")
class InternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WebhookDeliveryService deliveryService;
    @MockitoBean
    private InternalKeyValidator internalKeyValidator;
    @MockitoBean
    private InternalWebhookDispatchRequestParser requestParser;

    @Test
    @DisplayName("POST /api/internal/webhooks/dispatch - key inválida -> 401")
    void dispatch_invalidKey_returns401() throws Exception {
        // Given
        when(internalKeyValidator.isValid("bad")).thenReturn(false);

        // When / Then
        mockMvc.perform(post("/api/internal/webhooks/dispatch")
                        .header("X-Internal-Key", "bad")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":10,"eventType":"bot_published","payload":{"k":"v"}}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid or missing X-Internal-Key"));
        verifyNoInteractions(deliveryService);
    }

    @Test
    @DisplayName("POST /api/internal/webhooks/dispatch - falta userId -> 400")
    void dispatch_missingUserId_returns400() throws Exception {
        // Given
        when(internalKeyValidator.isValid(null)).thenReturn(true);

        // When / Then
        mockMvc.perform(post("/api/internal/webhooks/dispatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"eventType":"bot_published"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("userId and eventType required"));
        verifyNoInteractions(deliveryService);
    }

    @Test
    @DisplayName("POST /api/internal/webhooks/dispatch - ok -> 202 y llama dispatchEvent")
    void dispatch_ok_returns202() throws Exception {
        // Given
        when(internalKeyValidator.isValid("ok")).thenReturn(true);
        InternalWebhookDispatchRequest req = new InternalWebhookDispatchRequest(10L, WebhookEventType.bot_published, Map.of("k", "v"));
        when(requestParser.parse(anyMap())).thenReturn(req);

        // When / Then
        mockMvc.perform(post("/api/internal/webhooks/dispatch")
                        .header("X-Internal-Key", "ok")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":10,"eventType":"bot_published","payload":{"k":"v"}}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("accepted"))
                .andExpect(jsonPath("$.eventType").value("bot_published"));

        verify(deliveryService).dispatchEvent(eq(10L), eq(WebhookEventType.bot_published), argThat(m -> m != null && "v".equals(m.get("k"))));
    }
}

