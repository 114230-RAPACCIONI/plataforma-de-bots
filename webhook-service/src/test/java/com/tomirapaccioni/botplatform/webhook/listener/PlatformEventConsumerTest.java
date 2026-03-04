package com.tomirapaccioni.botplatform.webhook.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.service.WebhookDeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Tests unitarios del consumidor de eventos: verifica que al recibir un mensaje JSON (envelope)
 * se invoca WebhookDeliveryService.dispatchEvent con el userId, WebhookEventType y payload correctos.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PlatformEventConsumer")
class PlatformEventConsumerTest {

    @Mock
    private WebhookDeliveryService deliveryService;

    private PlatformEventConsumer consumer;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        consumer = new PlatformEventConsumer(deliveryService, objectMapper);
    }

    @Test
    @DisplayName("message.responded → dispatchEvent con message_processed")
    void handleMessage_messageResponded_callsDispatchWithMessageProcessed() throws Exception {
        String json = """
                {"eventId":"e1","eventType":"message.responded","timestamp":"2026-03-04T12:00:00Z","source":"bot-runtime","version":"1.0","userId":5,"payload":{"botId":"b1","sessionId":"s1"}}
                """;

        consumer.handleMessage(json);

        ArgumentCaptor<Long> userIdCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<WebhookEventType> eventTypeCaptor = ArgumentCaptor.forClass(WebhookEventType.class);
        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(deliveryService).dispatchEvent(userIdCaptor.capture(), eventTypeCaptor.capture(), payloadCaptor.capture());
        assertThat(userIdCaptor.getValue()).isEqualTo(5L);
        assertThat(eventTypeCaptor.getValue()).isEqualTo(WebhookEventType.message_processed);
        assertThat(payloadCaptor.getValue()).containsEntry("botId", "b1").containsEntry("sessionId", "s1");
    }

    @Test
    @DisplayName("subscription.updated → dispatchEvent con plan_upgraded")
    void handleMessage_subscriptionUpdated_callsDispatchWithPlanUpgraded() throws Exception {
        String json = """
                {"eventId":"e2","eventType":"subscription.updated","timestamp":"2026-03-04T12:00:00Z","source":"subscription-service","userId":10,"payload":{"plan":"PROFESSIONAL","status":"ACTIVE"}}
                """;

        consumer.handleSubscription(json);

        ArgumentCaptor<WebhookEventType> eventTypeCaptor = ArgumentCaptor.forClass(WebhookEventType.class);
        verify(deliveryService).dispatchEvent(eq(10L), eventTypeCaptor.capture(), any());
        assertThat(eventTypeCaptor.getValue()).isEqualTo(WebhookEventType.plan_upgraded);
    }

    @Test
    @DisplayName("limit.reached → dispatchEvent con limit_reached")
    void handleMessage_limitReached_callsDispatchWithLimitReached() throws Exception {
        String json = """
                {"eventId":"e3","eventType":"limit.reached","timestamp":"2026-03-04T12:00:00Z","source":"subscription-service","userId":7,"payload":{"messageCount":100,"messageLimit":100}}
                """;

        consumer.handleSubscription(json);

        ArgumentCaptor<WebhookEventType> eventTypeCaptor = ArgumentCaptor.forClass(WebhookEventType.class);
        verify(deliveryService).dispatchEvent(eq(7L), eventTypeCaptor.capture(), any());
        assertThat(eventTypeCaptor.getValue()).isEqualTo(WebhookEventType.limit_reached);
    }

    @Test
    @DisplayName("evento sin userId no llama dispatch")
    void handleMessage_noUserId_doesNotCallDispatch() throws Exception {
        String json = """
                {"eventId":"e4","eventType":"message.responded","timestamp":"2026-03-04T12:00:00Z","userId":null,"payload":{}}
                """;

        consumer.handleMessage(json);

        verify(deliveryService, never()).dispatchEvent(any(), any(), any());
    }

    @Test
    @DisplayName("eventType no mapeado no llama dispatch")
    void handleMessage_unknownEventType_doesNotCallDispatch() throws Exception {
        String json = """
                {"eventId":"e5","eventType":"payment.approved","timestamp":"2026-03-04T12:00:00Z","userId":1,"payload":{}}
                """;

        consumer.handleMessage(json);

        verify(deliveryService, never()).dispatchEvent(any(), any(), any());
    }
}
