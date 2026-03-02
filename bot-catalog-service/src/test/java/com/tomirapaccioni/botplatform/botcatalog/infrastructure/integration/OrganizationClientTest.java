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

@DisplayName("OrganizationClient")
class OrganizationClientTest {

    private OrganizationClient client;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        client = new OrganizationClient(restTemplate);
    }

    @Test
    @DisplayName("isConfigured - url vacía retorna false")
    void isConfigured_emptyUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured - url configurada retorna true")
    void isConfigured_withUrl_returnsTrue() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://identity:8081");
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("hasRoleAtLeast - no configurado retorna false")
    void hasRoleAtLeast_notConfigured_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "");
        assertThat(client.hasRoleAtLeast(1L, 1L, "VIEWER")).isFalse();
    }

    @Test
    @DisplayName("hasRoleAtLeast - organizationId null retorna false")
    void hasRoleAtLeast_nullOrgId_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://identity");
        assertThat(client.hasRoleAtLeast(null, 1L, "VIEWER")).isFalse();
    }

    @Test
    @DisplayName("hasRoleAtLeast - userId null retorna false")
    void hasRoleAtLeast_nullUserId_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://identity");
        assertThat(client.hasRoleAtLeast(1L, null, "VIEWER")).isFalse();
    }

    @Test
    @DisplayName("hasRoleAtLeast - respuesta 200 retorna true")
    void hasRoleAtLeast_success_returnsTrue() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://identity:8081");
        ReflectionTestUtils.setField(client, "internalKey", "key");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(), HttpStatus.OK));

        assertThat(client.hasRoleAtLeast(1L, 1L, "VIEWER")).isTrue();
    }

    @Test
    @DisplayName("hasRoleAtLeast - excepción retorna false")
    void hasRoleAtLeast_exception_returnsFalse() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://identity");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenThrow(new RuntimeException("Network error"));

        assertThat(client.hasRoleAtLeast(1L, 1L, "VIEWER")).isFalse();
    }

    @Test
    @DisplayName("hasRoleAtLeast - minRole null usa VIEWER")
    void hasRoleAtLeast_nullMinRole_usesViewer() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://identity");
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(), eq(Map.class)))
                .thenReturn(new ResponseEntity<>(Map.of(), HttpStatus.OK));

        assertThat(client.hasRoleAtLeast(1L, 1L, null)).isTrue();
    }
}
