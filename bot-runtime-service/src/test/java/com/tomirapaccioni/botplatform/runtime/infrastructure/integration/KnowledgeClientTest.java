package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("KnowledgeClient")
class KnowledgeClientTest {

    @Mock
    private RestTemplate restTemplate;

    private KnowledgeClient client;

    @BeforeEach
    void setUp() {
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.ofDefaults();
        client = new KnowledgeClient(restTemplate, registry);
        ReflectionTestUtils.setField(client, "knowledgeServiceUrl", "http://localhost:8091");
        ReflectionTestUtils.setField(client, "internalKey", "test-key");
    }

    @Test
    @DisplayName("isConfigured retorna false cuando url vacía")
    void isConfigured_urlVacia_retornaFalse() {
        ReflectionTestUtils.setField(client, "knowledgeServiceUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured retorna true cuando url configurada")
    void isConfigured_urlConfigurada_retornaTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("search retorna vacía cuando botId null")
    void search_botIdNull_retornaVacia() {
        assertThat(client.search(null, "query", 5)).isEmpty();
    }

    @Test
    @DisplayName("search retorna vacía cuando query null")
    void search_queryNull_retornaVacia() {
        assertThat(client.search("bot-1", null, 5)).isEmpty();
    }

    @Test
    @DisplayName("search retorna vacía cuando query blank")
    void search_queryBlank_retornaVacia() {
        assertThat(client.search("bot-1", "   ", 5)).isEmpty();
    }

    @Test
    @DisplayName("search retorna chunks cuando respuesta ok")
    void search_respuestaOk_retornaChunks() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<Map<String, Object>>) any()))
                .thenReturn(ResponseEntity.ok(Map.of("chunks", List.of("chunk1", "chunk2"))));

        assertThat(client.search("bot-1", "query", 5)).containsExactly("chunk1", "chunk2");
    }

    @Test
    @DisplayName("search limita topK entre 1 y 20")
    void search_limitaTopK() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<Map<String, Object>>) any()))
                .thenReturn(ResponseEntity.ok(Map.of("chunks", List.<String>of())));

        client.search("bot-1", "q", 100);
        verify(restTemplate).exchange(contains("topK=20"), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<Map<String, Object>>) any());

        client.search("bot-1", "q", 0);
        verify(restTemplate, atLeast(1)).exchange(contains("topK=1"), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<Map<String, Object>>) any());
    }

    @Test
    @DisplayName("search retorna vacía cuando chunks no es lista de strings")
    void search_chunksNoString_retornaVacia() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<Map<String, Object>>) any()))
                .thenReturn(ResponseEntity.ok(Map.of("chunks", List.of(1, 2))));

        assertThat(client.search("bot-1", "query", 5)).isEmpty();
    }

    @Test
    @DisplayName("search ante excepción retorna vacía")
    void search_excepcion_retornaVacia() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<Map<String, Object>>) any()))
                .thenThrow(new RuntimeException("Error"));

        assertThat(client.search("bot-1", "query", 5)).isEmpty();
    }
}
