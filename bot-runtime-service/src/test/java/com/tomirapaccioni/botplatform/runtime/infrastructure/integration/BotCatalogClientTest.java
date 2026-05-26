package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import com.tomirapaccioni.botplatform.runtime.domain.bot.Bot;
import com.tomirapaccioni.botplatform.runtime.domain.bot.BotConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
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
@DisplayName("BotCatalogClient")
class BotCatalogClientTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Mock
    private CircuitBreaker circuitBreaker;

    private BotCatalogClient client;

    @BeforeEach
    void setUp() {
        client = new BotCatalogClient(restTemplate, circuitBreakerRegistry);
        ReflectionTestUtils.setField(client, "botCatalogUrl", "http://localhost:8080");
        ReflectionTestUtils.setField(client, "internalKey", "test-key");
        Mockito.lenient().when(circuitBreakerRegistry.circuitBreaker(anyString())).thenReturn(circuitBreaker);
        Mockito.lenient().when(circuitBreaker.executeSupplier(any())).thenAnswer(inv -> {
            Object supplier = inv.getArgument(0);
            return supplier != null ? ((java.util.function.Supplier<?>) supplier).get() : null;
        });
    }

    @Test
    @DisplayName("isConfigured retorna false cuando url vacía")
    void isConfigured_urlVacia_retornaFalse() {
        ReflectionTestUtils.setField(client, "botCatalogUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured retorna false cuando url null")
    void isConfigured_urlNull_retornaFalse() {
        BotCatalogClient c = new BotCatalogClient(restTemplate, circuitBreakerRegistry);
        assertThat(c.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured retorna true cuando url configurada")
    void isConfigured_urlConfigurada_retornaTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("getBotById retorna empty cuando botId null")
    void getBotById_botIdNull_retornaEmpty() {
        assertThat(client.getBotById(null)).isEmpty();
    }

    @Test
    @DisplayName("getBotById retorna bot cuando respuesta 200")
    void getBotById_respuesta200_retornaBot() {
        Bot bot = Bot.builder().id("bot-1").name("Test").build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(Bot.class)))
                .thenReturn(ResponseEntity.ok(bot));

        assertThat(client.getBotById("bot-1")).contains(bot);
    }

    @Test
    @DisplayName("getBotById retorna empty cuando respuesta sin body")
    void getBotById_sinBody_retornaEmpty() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(Bot.class)))
                .thenReturn(ResponseEntity.ok().build());

        assertThat(client.getBotById("bot-1")).isEmpty();
    }

    @Test
    @DisplayName("getBotById retorna empty cuando excepción")
    void getBotById_excepcion_retornaEmpty() {
        when(circuitBreaker.executeSupplier(any())).thenThrow(new RuntimeException("Network error"));

        assertThat(client.getBotById("bot-1")).isEmpty();
    }

    @Test
    @DisplayName("isBotActive retorna false cuando botId null")
    void isBotActive_botIdNull_retornaFalse() {
        assertThat(client.isBotActive(null)).isFalse();
    }

    @Test
    @DisplayName("isBotActive retorna true cuando respuesta active true")
    void isBotActive_respuestaActiveTrue_retornaTrue() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of("active", true)));

        assertThat(client.isBotActive("bot-1")).isTrue();
    }

    @Test
    @DisplayName("isBotActive retorna false cuando respuesta active false")
    void isBotActive_respuestaActiveFalse_retornaFalse() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of("active", false)));

        assertThat(client.isBotActive("bot-1")).isFalse();
    }

    @Test
    @DisplayName("getBotConfig retorna config cuando respuesta 200")
    void getBotConfig_respuesta200_retornaConfig() {
        BotConfig config = BotConfig.builder().model("gpt-4").build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(BotConfig.class)))
                .thenReturn(ResponseEntity.ok(config));

        assertThat(client.getBotConfig("bot-1")).contains(config);
    }

    @Test
    @DisplayName("getBotConfig retorna empty cuando botId null")
    void getBotConfig_botIdNull_retornaEmpty() {
        assertThat(client.getBotConfig(null)).isEmpty();
    }

    @Test
    @DisplayName("getBotsByUserId retorna lista cuando respuesta 200")
    void getBotsByUserId_respuesta200_retornaLista() {
        List<Bot> bots = List.of(Bot.builder().id("b1").build());
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), (ParameterizedTypeReference<List<Bot>>) any()))
                .thenReturn(ResponseEntity.ok(bots));

        assertThat(client.getBotsByUserId(1L)).isEqualTo(bots);
    }

    @Test
    @DisplayName("getBotsByUserId retorna vacía cuando userId null")
    void getBotsByUserId_userIdNull_retornaVacia() {
        assertThat(client.getBotsByUserId(null)).isEmpty();
    }

    @Test
    @DisplayName("getBotsByUserId retorna vacía cuando excepción")
    void getBotsByUserId_excepcion_retornaVacia() {
        when(circuitBreaker.executeSupplier(any())).thenThrow(new RuntimeException("Error"));

        assertThat(client.getBotsByUserId(1L)).isEmpty();
    }
}
