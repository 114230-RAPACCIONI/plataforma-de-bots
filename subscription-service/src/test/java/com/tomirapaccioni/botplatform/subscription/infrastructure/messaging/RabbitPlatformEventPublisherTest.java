package com.tomirapaccioni.botplatform.subscription.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tomirapaccioni.botplatform.events.EventType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RabbitPlatformEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private RabbitPlatformEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new RabbitPlatformEventPublisher(rabbitTemplate, objectMapper);
    }

    @Test
    @DisplayName("GIVEN eventType and payload WHEN publish THEN sends to exchange with correct routing key")
    void givenEventTypeAndPayload_whenPublish_thenSendsToExchange() {
        // Given
        Long userId = 1L;
        Map<String, Object> payload = Map.of("plan", "STARTER");

        // When
        publisher.publish(EventType.SUBSCRIPTION_UPDATED, userId, payload);

        // Then
        ArgumentCaptor<String> routingKeyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitPlatformEventPublisher.EXCHANGE_SUBSCRIPTIONS),
                routingKeyCaptor.capture(),
                messageCaptor.capture());

        assertThat(routingKeyCaptor.getValue()).isEqualTo("subscription.updated");
        assertThat(messageCaptor.getValue()).contains("\"userId\":1");
        assertThat(messageCaptor.getValue()).contains("\"plan\":\"STARTER\"");
        assertThat(messageCaptor.getValue()).contains("\"eventType\":\"subscription.updated\"");
    }

    @Test
    @DisplayName("GIVEN null eventType WHEN publish THEN does nothing")
    void givenNullEventType_whenPublish_thenDoesNothing() {
        // When
        publisher.publish(null, 1L, Map.of());

        // Then
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("GIVEN null payload WHEN publish THEN uses empty map")
    void givenNullPayload_whenPublish_thenUsesEmptyMap() {
        // When
        publisher.publish(EventType.LIMIT_REACHED, 2L, null);

        // Then
        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitPlatformEventPublisher.EXCHANGE_SUBSCRIPTIONS),
                eq("limit.reached"),
                messageCaptor.capture());
        assertThat(messageCaptor.getValue()).contains("\"userId\":2");
    }
}
