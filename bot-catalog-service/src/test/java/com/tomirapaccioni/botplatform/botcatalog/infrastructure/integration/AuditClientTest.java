package com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("AuditClient")
class AuditClientTest {

    private AuditClient client;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new AuditClient(restTemplate);
    }

    @Test
    @DisplayName("record - url vacía no llama RestTemplate")
    void record_emptyUrl_doesNotCallRestTemplate() {
        ReflectionTestUtils.setField(client, "auditServiceUrl", "");

        client.record(1L, "create_bot", "bot", "bot-1", "My Bot");

        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("record - url null no llama RestTemplate")
    void record_nullUrl_doesNotCallRestTemplate() {
        ReflectionTestUtils.setField(client, "auditServiceUrl", null);

        client.record(1L, "create_bot", "bot", "bot-1", "My Bot");

        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("record - url configurada llama RestTemplate")
    void record_configured_callsRestTemplate() {
        ReflectionTestUtils.setField(client, "auditServiceUrl", "http://audit:8090");
        ReflectionTestUtils.setField(client, "internalKey", "key");

        client.record(1L, "create_bot", "bot", "bot-1", "My Bot");

        verify(restTemplate).postForEntity(anyString(), any(), eq(java.util.Map.class));
    }

    @Test
    @DisplayName("record - excepción no propaga")
    void record_exception_doesNotPropagate() {
        ReflectionTestUtils.setField(client, "auditServiceUrl", "http://audit");
        when(restTemplate.postForEntity(anyString(), any(), eq(java.util.Map.class)))
                .thenThrow(new RuntimeException("Network error"));

        client.record(1L, "create_bot", "bot", "bot-1", null);
        // No exception thrown
    }
}
