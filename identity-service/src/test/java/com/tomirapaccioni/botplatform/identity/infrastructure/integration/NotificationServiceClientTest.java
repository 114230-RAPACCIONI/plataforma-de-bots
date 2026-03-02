package com.tomirapaccioni.botplatform.identity.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceClientTest {

    @Mock
    private RestTemplate restTemplate;

    private NotificationServiceClient client;

    @BeforeEach
    void setUp() {
        client = new NotificationServiceClient(restTemplate);
        ReflectionTestUtils.setField(client, "notificationUrl", "http://notification-service");
    }

    @Test
    void isConfigured_whenUrlSet_returnsTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    void isConfigured_whenUrlBlank_returnsFalse() {
        ReflectionTestUtils.setField(client, "notificationUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    void sendVerificationEmail_whenConfiguredAndSuccess_returnsTrue() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(), eq(Map.class)))
                .thenReturn(ResponseEntity.ok(Map.of("sent", true)));

        boolean result = client.sendVerificationEmail("u@test.com", "User", "http://verify");

        assertThat(result).isTrue();
    }

    @Test
    void sendPasswordResetEmail_whenConfiguredAndSuccess_returnsTrue() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(), eq(Map.class)))
                .thenReturn(ResponseEntity.ok(Map.of("sent", true)));

        boolean result = client.sendPasswordResetEmail("u@test.com", "User", "http://reset");

        assertThat(result).isTrue();
    }
}
