package com.tomirapaccioni.botplatform.webhook.controller;

import com.tomirapaccioni.botplatform.webhook.WebhookServiceApplication;
import com.tomirapaccioni.botplatform.webhook.config.security.CurrentUserProvider;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.service.WebhookDeliveryService;
import com.tomirapaccioni.botplatform.webhook.service.WebhookEndpointService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = WebhookServiceApplication.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@DisplayName("WebhookController")
class WebhookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private WebhookEndpointService endpointService;
    @MockitoBean
    private WebhookDeliveryService deliveryService;
    @MockitoBean
    private CurrentUserProvider currentUserProvider;

    @Test
    @DisplayName("POST /api/webhooks - sin usuario -> 401")
    void create_withoutUser_returns401() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.empty());

        // When / Then
        mockMvc.perform(post("/api/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com","events":["bot_published"]}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/webhooks - ok -> 201 y devuelve secret")
    void create_ok_returns201() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        WebhookEndpoint endpoint = WebhookEndpoint.builder()
                .id(1L)
                .userId(10L)
                .url("https://example.com")
                .secret("s3cr3t")
                .events(List.of(WebhookEventType.bot_published))
                .active(true)
                .createdAt(LocalDateTime.parse("2026-01-01T00:00:00"))
                .build();
        when(endpointService.create(eq(10L), eq("https://example.com"), any(), anyList()))
                .thenReturn(endpoint);

        // When / Then
        mockMvc.perform(post("/api/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com","secret":null,"events":["bot_published"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.url").value("https://example.com"))
                .andExpect(jsonPath("$.secret").value("s3cr3t"))
                .andExpect(jsonPath("$.events[0]").value("bot_published"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @DisplayName("POST /api/webhooks - service lanza IllegalArgumentException -> 400")
    void create_serviceThrows_returns400() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(endpointService.create(anyLong(), anyString(), any(), anyList()))
                .thenThrow(new IllegalArgumentException("bad"));

        // When / Then
        mockMvc.perform(post("/api/webhooks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com","events":["bot_published"]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/webhooks - ok -> 200")
    void list_ok_returns200() throws Exception {
        // Given
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        WebhookEndpoint endpoint = WebhookEndpoint.builder()
                .id(1L)
                .userId(10L)
                .url("https://example.com")
                .secret("s")
                .events(List.of(WebhookEventType.bot_published))
                .active(true)
                .createdAt(LocalDateTime.parse("2026-01-01T00:00:00"))
                .build();
        when(endpointService.findByUserId(10L)).thenReturn(List.of(endpoint));

        // When / Then
        mockMvc.perform(get("/api/webhooks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].secret").value("***"));
    }

    @Test
    @DisplayName("GET /api/webhooks/{id} - encontrado -> 200")
    void getById_found_returns200() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        WebhookEndpoint endpoint = WebhookEndpoint.builder()
                .id(1L).userId(10L).url("https://example.com").secret("s")
                .events(List.of(WebhookEventType.bot_published)).active(true)
                .createdAt(LocalDateTime.parse("2026-01-01T00:00:00")).build();
        when(endpointService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(endpoint));

        mockMvc.perform(get("/api/webhooks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.secret").value("***"));
    }

    @Test
    @DisplayName("GET /api/webhooks/{id} - no encontrado -> 404")
    void getById_notFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(endpointService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/webhooks/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /api/webhooks/{id} - eliminado -> 204")
    void delete_found_returns204() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(endpointService.deleteByIdAndUserId(1L, 10L)).thenReturn(true);

        mockMvc.perform(delete("/api/webhooks/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /api/webhooks/{id} - no encontrado -> 404")
    void delete_notFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(endpointService.deleteByIdAndUserId(1L, 10L)).thenReturn(false);

        mockMvc.perform(delete("/api/webhooks/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/webhooks/{id}/deliveries - endpoint no encontrado -> 404")
    void getDeliveries_endpointNotFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(endpointService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/api/webhooks/1/deliveries"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/webhooks/{id}/deliveries - ok -> 200")
    void getDeliveries_ok_returns200() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        WebhookEndpoint endpoint = WebhookEndpoint.builder().id(1L).userId(10L).build();
        when(endpointService.findByIdAndUserId(1L, 10L)).thenReturn(Optional.of(endpoint));
        when(deliveryService.getDeliveriesByEndpointId(1L, 20)).thenReturn(List.of());

        mockMvc.perform(get("/api/webhooks/1/deliveries"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/webhooks/deliveries/{id}/retry - ok -> 202")
    void retryDelivery_ok_returns202() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(deliveryService.retryDelivery(5L, 10L)).thenReturn(true);

        mockMvc.perform(post("/api/webhooks/deliveries/5/retry"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("accepted"));
    }

    @Test
    @DisplayName("POST /api/webhooks/deliveries/{id}/retry - no encontrado -> 404")
    void retryDelivery_notFound_returns404() throws Exception {
        when(currentUserProvider.getCurrentUserId()).thenReturn(Optional.of(10L));
        when(deliveryService.retryDelivery(5L, 10L)).thenReturn(false);

        mockMvc.perform(post("/api/webhooks/deliveries/5/retry"))
                .andExpect(status().isNotFound());
    }
}

