package com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("SubscriptionClient")
class SubscriptionClientTest {

    private SubscriptionClient client;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new SubscriptionClient(restTemplate);
    }

    @Test
    @DisplayName("isConfigured - url vacía retorna false")
    void isConfigured_emptyUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured - url configurada retorna true")
    void isConfigured_withUrl_returnsTrue() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://subscription:8084");
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("canCreateBot - no configurado retorna true (compatibilidad)")
    void canCreateBot_notConfigured_returnsTrue() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");
        assertThat(client.canCreateBot(1L, 5)).isTrue();
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("canCreateBot - respuesta allowed true retorna true")
    void canCreateBot_allowedTrue_returnsTrue() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://subscription");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of("allowed", true), HttpStatus.OK));

        assertThat(client.canCreateBot(1L, 2)).isTrue();
    }

    @Test
    @DisplayName("canCreateBot - respuesta allowed false retorna false")
    void canCreateBot_allowedFalse_returnsFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://subscription");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of("allowed", false), HttpStatus.OK));

        assertThat(client.canCreateBot(1L, 10)).isFalse();
    }

    @Test
    @DisplayName("canCreateBot - excepción con fail-open=false retorna false")
    void canCreateBot_exception_failOpenFalse_returnsFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://subscription");
        ReflectionTestUtils.setField(client, "botLimitFailOpen", false);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenThrow(new RuntimeException("Service unavailable"));

        assertThat(client.canCreateBot(1L, 5)).isFalse();
    }

    @Test
    @DisplayName("canCreateBot - excepción con fail-open=true retorna true (solo dev)")
    void canCreateBot_exception_failOpenTrue_returnsTrue() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://subscription");
        ReflectionTestUtils.setField(client, "botLimitFailOpen", true);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenThrow(new RuntimeException("Service unavailable"));

        assertThat(client.canCreateBot(1L, 5)).isTrue();
    }

    @Test
    @DisplayName("canCreateBot - respuesta 4xx retorna false")
    void canCreateBot_4xx_returnsFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://subscription");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(), HttpStatus.FORBIDDEN));

        assertThat(client.canCreateBot(1L, 10)).isFalse();
    }
}
