package com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("WebhookClient")
class WebhookClientTest {

    private WebhookClient client;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new WebhookClient(restTemplate);
    }

    @Test
    @DisplayName("isConfigured - url vacía retorna false")
    void isConfigured_emptyUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "webhookUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured - url configurada retorna true")
    void isConfigured_withUrl_returnsTrue() {
        ReflectionTestUtils.setField(client, "webhookUrl", "http://webhook:8089");
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("dispatch - no configurado no llama RestTemplate")
    void dispatch_notConfigured_doesNotCallRestTemplate() {
        ReflectionTestUtils.setField(client, "webhookUrl", "");
        client.dispatch(1L, "event", Map.of("key", "value"));
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("dispatch - userId null no llama RestTemplate")
    void dispatch_nullUserId_doesNotCallRestTemplate() {
        ReflectionTestUtils.setField(client, "webhookUrl", "http://webhook");
        client.dispatch(null, "event", Map.of());
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("dispatch - eventType null no llama RestTemplate")
    void dispatch_nullEventType_doesNotCallRestTemplate() {
        ReflectionTestUtils.setField(client, "webhookUrl", "http://webhook");
        client.dispatch(1L, null, Map.of());
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("dispatch - configurado llama RestTemplate")
    void dispatch_configured_callsRestTemplate() {
        ReflectionTestUtils.setField(client, "webhookUrl", "http://webhook:8089");
        ReflectionTestUtils.setField(client, "internalKey", "key");

        client.dispatch(1L, "bot_published", Map.of("botId", "b1", "versionNumber", 1));

        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), any(), eq(Map.class));
    }

    @Test
    @DisplayName("dispatch - payload null usa Map vacío")
    void dispatch_nullPayload_usesEmptyMap() {
        ReflectionTestUtils.setField(client, "webhookUrl", "http://webhook");

        client.dispatch(1L, "event", null);

        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), any(), eq(Map.class));
    }

    @Test
    @DisplayName("dispatch - excepción no propaga")
    void dispatch_exception_doesNotPropagate() {
        ReflectionTestUtils.setField(client, "webhookUrl", "http://webhook");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(), eq(Map.class)))
                .thenThrow(new RuntimeException("Network error"));

        client.dispatch(1L, "event", Map.of());
        // No exception thrown
    }
}
