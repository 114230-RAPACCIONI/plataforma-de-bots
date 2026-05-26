package com.tomirapaccioni.botplatform.identity.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditClientTest {

    @Mock
    private RestTemplate restTemplate;

    private AuditClient auditClient;

    @BeforeEach
    void setUp() {
        auditClient = new AuditClient(restTemplate);
        ReflectionTestUtils.setField(auditClient, "auditServiceUrl", "http://audit-service");
        ReflectionTestUtils.setField(auditClient, "internalKey", "secret");
    }

    @Test
    void record_whenUrlConfigured_sendsRequest() {
        auditClient.record(1L, "login", null, null, null);

        verify(restTemplate).postForEntity(
                eq("http://audit-service/api/internal/audit/events"),
                any(),
                eq(Map.class)
        );
    }

    @Test
    void record_whenUrlBlank_doesNothing() {
        ReflectionTestUtils.setField(auditClient, "auditServiceUrl", "");

        auditClient.record(1L, "login", null, null, null);

        verify(restTemplate, never()).postForEntity(anyString(), any(), any(Class.class));
    }
}
