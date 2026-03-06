package com.tomirapaccioni.botplatform.apikey.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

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
        ReflectionTestUtils.setField(client, "auditServiceUrl", "http://localhost:8090");
        ReflectionTestUtils.setField(client, "internalKey", "test-key");
    }

    @Test
    @DisplayName("record - url vacía no hace llamada")
    void record_emptyUrl_noCall() {
        ReflectionTestUtils.setField(client, "auditServiceUrl", "");

        client.record(1L, "create_api_key", "api_key", "1", "My Key");

        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("record - url null no hace llamada")
    void record_nullUrl_noCall() {
        ReflectionTestUtils.setField(client, "auditServiceUrl", null);

        client.record(1L, "create_api_key", "api_key", "1", "My Key");

        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("record - url configurada hace POST")
    void record_configuredUrl_doesPost() {
        client.record(1L, "create_api_key", "api_key", "1", "My Key");

        verify(restTemplate).postForEntity(anyString(), any(), eq(Map.class));
    }

    @Test
    @DisplayName("record - excepción no propaga (async)")
    void record_exception_doesNotPropagate() {
        when(restTemplate.postForEntity(anyString(), any(), eq(Map.class)))
                .thenThrow(new RuntimeException("Connection refused"));

        client.record(1L, "create_api_key", "api_key", "1", "My Key");

        verify(restTemplate).postForEntity(anyString(), any(), eq(Map.class));
    }
}
