package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebhookClient")
class WebhookClientTest {

    @Mock
    private RestTemplate restTemplate;

    private WebhookClient client;

    @BeforeEach
    void setUp() {
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.ofDefaults();
        client = new WebhookClient(restTemplate, registry);
        ReflectionTestUtils.setField(client, "webhookUrl", "http://localhost:8089");
        ReflectionTestUtils.setField(client, "internalKey", "test-key");
    }

    @Test
    @DisplayName("isConfigured retorna false cuando url vacía")
    void isConfigured_urlVacia_retornaFalse() {
        ReflectionTestUtils.setField(client, "webhookUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured retorna true cuando url configurada")
    void isConfigured_urlConfigurada_retornaTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("dispatch no hace nada cuando userId null")
    void dispatch_userIdNull_noHaceNada() {
        client.dispatch(null, "event", Map.of());
        verify(restTemplate, never()).exchange(anyString(), any(HttpMethod.class), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("dispatch no hace nada cuando eventType null")
    void dispatch_eventTypeNull_noHaceNada() {
        client.dispatch(1L, null, Map.of());
        verify(restTemplate, never()).exchange(anyString(), any(HttpMethod.class), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("dispatch no hace nada cuando no configurado")
    void dispatch_noConfigurado_noHaceNada() {
        ReflectionTestUtils.setField(client, "webhookUrl", "");
        client.dispatch(1L, "event", Map.of());
        verify(restTemplate, never()).exchange(anyString(), any(HttpMethod.class), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("dispatch invoca POST cuando configurado")
    void dispatch_configurado_invocaPost() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of()));

        client.dispatch(1L, "message_processed", Map.of("botId", "b1"));

        verify(restTemplate).exchange(contains("/api/internal/webhooks/dispatch"), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("dispatch con payload null usa map vacío")
    void dispatch_payloadNull_usaMapVacio() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of()));

        client.dispatch(1L, "event", null);

        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("dispatch ante excepción no relanza")
    void dispatch_excepcion_noRelaña() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class)))
                .thenThrow(new RuntimeException("Network error"));

        client.dispatch(1L, "event", Map.of());
        // no exception
    }
}
