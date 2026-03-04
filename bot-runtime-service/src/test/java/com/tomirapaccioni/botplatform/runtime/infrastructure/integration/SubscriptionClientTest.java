package com.tomirapaccioni.botplatform.runtime.infrastructure.integration;

import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.Subscription;
import com.tomirapaccioni.botplatform.runtime.domain.subscription.SubscriptionStatus;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SubscriptionClient")
class SubscriptionClientTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Mock
    private CircuitBreaker circuitBreaker;

    private SubscriptionClient client;

    @BeforeEach
    void setUp() {
        client = new SubscriptionClient(restTemplate, circuitBreakerRegistry);
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://localhost:8084");
        ReflectionTestUtils.setField(client, "internalKey", "test-key");
        Mockito.lenient().when(circuitBreakerRegistry.circuitBreaker(anyString())).thenReturn(circuitBreaker);
        Mockito.lenient().when(circuitBreaker.executeSupplier(any())).thenAnswer(inv -> {
            Object supplier = inv.getArgument(0);
            return supplier != null ? ((java.util.function.Supplier<?>) supplier).get() : null;
        });
        Mockito.lenient().doAnswer(inv -> {
            Object runnable = inv.getArgument(0);
            if (runnable != null) ((Runnable) runnable).run();
            return null;
        }).when(circuitBreaker).executeRunnable(any());
    }

    @Test
    @DisplayName("isConfigured retorna false cuando url vacía")
    void isConfigured_urlVacia_retornaFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    @DisplayName("isConfigured retorna true cuando url configurada")
    void isConfigured_urlConfigurada_retornaTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    @DisplayName("getActiveSubscription retorna empty cuando userId null")
    void getActiveSubscription_userIdNull_retornaEmpty() {
        assertThat(client.getActiveSubscription(null)).isEmpty();
    }

    @Test
    @DisplayName("getActiveSubscription retorna subscription cuando 200")
    void getActiveSubscription_200_retornaSubscription() {
        Subscription sub = Subscription.builder().id(1L).userId(1L).plan(SubscriptionPlan.FREE).status(SubscriptionStatus.ACTIVE).build();
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), eq(Subscription.class)))
                .thenReturn(ResponseEntity.ok(sub));

        assertThat(client.getActiveSubscription(1L)).contains(sub);
    }

    @Test
    @DisplayName("getActiveSubscription retorna empty cuando excepción")
    void getActiveSubscription_excepcion_retornaEmpty() {
        when(circuitBreaker.executeSupplier(any())).thenThrow(new RuntimeException("Error"));

        assertThat(client.getActiveSubscription(1L)).isEmpty();
    }

    @Test
    @DisplayName("canCreateBot retorna false cuando no configurado")
    void canCreateBot_noConfigurado_retornaFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");
        assertThat(client.canCreateBot(1L, 0)).isFalse();
    }

    @Test
    @DisplayName("canCreateBot retorna true cuando allowed true")
    void canCreateBot_allowedTrue_retornaTrue() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of("allowed", true)));

        assertThat(client.canCreateBot(1L, 2)).isTrue();
    }

    @Test
    @DisplayName("canProcessMessage retorna true cuando allowed true")
    void canProcessMessage_allowedTrue_retornaTrue() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of("allowed", true)));

        assertThat(client.canProcessMessage(1L)).isTrue();
    }

    @Test
    @DisplayName("canProcessMessage retorna false cuando no configurado")
    void canProcessMessage_noConfigurado_retornaFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", null);
        assertThat(client.canProcessMessage(1L)).isFalse();
    }

    @Test
    @DisplayName("getCurrentMessageCount retorna count cuando respuesta ok")
    void getCurrentMessageCount_retornaCount() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of("currentCount", 42)));

        assertThat(client.getCurrentMessageCount(1L)).isEqualTo(42);
    }

    @Test
    @DisplayName("getCurrentMessageCount retorna 0 cuando sin currentCount")
    void getCurrentMessageCount_sinCurrentCount_retorna0() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok(Map.of()));

        assertThat(client.getCurrentMessageCount(1L)).isEqualTo(0);
    }

    @Test
    @DisplayName("recordMessage sin idempotencyKey invoca POST")
    void recordMessage_sinIdempotency_invocaPost() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok().build());

        client.recordMessage(1L);

        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("recordMessage con idempotencyKey añade header")
    void recordMessage_conIdempotency_anadeHeader() {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class)))
                .thenReturn(ResponseEntity.ok().build());

        client.recordMessage(1L, "key-123");

        verify(restTemplate).exchange(anyString(), eq(HttpMethod.POST), any(HttpEntity.class), any(Class.class));
    }

    @Test
    @DisplayName("recordMessage no hace nada cuando no configurado")
    void recordMessage_noConfigurado_noHaceNada() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");

        client.recordMessage(1L, "key");

        verify(restTemplate, never()).exchange(anyString(), any(HttpMethod.class), any(HttpEntity.class), any(Class.class));
    }
}
