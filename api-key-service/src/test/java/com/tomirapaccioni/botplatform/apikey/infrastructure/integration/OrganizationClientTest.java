package com.tomirapaccioni.botplatform.apikey.infrastructure.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("OrganizationClient")
class OrganizationClientTest {

    private OrganizationClient client;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new OrganizationClient(restTemplate);
        ReflectionTestUtils.setField(client, "identityUrl", "http://localhost:8081");
        ReflectionTestUtils.setField(client, "internalKey", "test-key");
    }

    @Test
    @DisplayName("isConfigured - url vacía retorna false")
    void isConfigured_emptyUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "");

        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured - url null retorna false")
    void isConfigured_nullUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", null);

        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured - url configurada retorna true")
    void isConfigured_configuredUrl_returnsTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("hasRoleAtLeast - no configurado retorna false")
    void hasRoleAtLeast_notConfigured_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "");

        assertThat(client.hasRoleAtLeast(1L, 1L, "MEMBER")).isFalse();
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("hasRoleAtLeast - organizationId null retorna false")
    void hasRoleAtLeast_nullOrgId_returnsFalse() {
        assertThat(client.hasRoleAtLeast(null, 1L, "MEMBER")).isFalse();
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("hasRoleAtLeast - userId null retorna false")
    void hasRoleAtLeast_nullUserId_returnsFalse() {
        assertThat(client.hasRoleAtLeast(1L, null, "MEMBER")).isFalse();
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("hasRoleAtLeast - respuesta 200 retorna true")
    void hasRoleAtLeast_response200_returnsTrue() {
        when(restTemplate.exchange(anyString(), any(), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(), HttpStatus.OK));

        assertThat(client.hasRoleAtLeast(1L, 1L, "MEMBER")).isTrue();
    }

    @Test
    @DisplayName("hasRoleAtLeast - respuesta 403 retorna false")
    void hasRoleAtLeast_response403_returnsFalse() {
        when(restTemplate.exchange(anyString(), any(), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(), HttpStatus.FORBIDDEN));

        assertThat(client.hasRoleAtLeast(1L, 1L, "MEMBER")).isFalse();
    }

    @Test
    @DisplayName("hasRoleAtLeast - excepción retorna false")
    void hasRoleAtLeast_exception_returnsFalse() {
        when(restTemplate.exchange(anyString(), any(), any(), eq(Map.class)))
                .thenThrow(new RuntimeException("Connection refused"));

        assertThat(client.hasRoleAtLeast(1L, 1L, "MEMBER")).isFalse();
    }
}
