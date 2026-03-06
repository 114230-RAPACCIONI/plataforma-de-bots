package com.tomirapaccioni.botplatform.audit.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tomirapaccioni.botplatform.audit.application.service.AuditService;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditEventConsumerTest {

    @Mock
    private AuditService auditService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private AuditEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new AuditEventConsumer(auditService, objectMapper);
    }

    @Test
    @DisplayName("handleSubscriptionEvent with valid payload records audit")
    void handleSubscriptionEvent_validPayload_recordsAudit() throws Exception {
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-1")
                .eventType("subscription.updated")
                .userId(1L)
                .payload(Map.of("plan", "STARTER"))
                .build();
        byte[] message = objectMapper.writeValueAsBytes(envelope);

        consumer.handleSubscriptionEvent(message);

        verify(auditService).recordFromPlatformEvent("subscription.updated", 1L, "ev-1", Map.of("plan", "STARTER"));
    }

    @Test
    @DisplayName("handlePaymentEvent with valid payload records audit")
    void handlePaymentEvent_validPayload_recordsAudit() throws Exception {
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-2")
                .eventType("payment.approved")
                .userId(2L)
                .payload(Map.of("externalPaymentId", "mp-123"))
                .build();
        byte[] message = objectMapper.writeValueAsBytes(envelope);

        consumer.handlePaymentEvent(message);

        verify(auditService).recordFromPlatformEvent("payment.approved", 2L, "ev-2", Map.of("externalPaymentId", "mp-123"));
    }

    @Test
    @DisplayName("handleMessageEvent with valid payload records audit")
    void handleMessageEvent_validPayload_recordsAudit() throws Exception {
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-3")
                .eventType("message.responded")
                .userId(3L)
                .payload(Map.of("sessionId", "sess-1"))
                .build();
        byte[] message = objectMapper.writeValueAsBytes(envelope);

        consumer.handleMessageEvent(message);

        verify(auditService).recordFromPlatformEvent("message.responded", 3L, "ev-3", Map.of("sessionId", "sess-1"));
    }

    @Test
    @DisplayName("userId null skips recording")
    void userIdNull_skipsRecording() throws Exception {
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-4")
                .eventType("subscription.updated")
                .userId(null)
                .payload(Map.of())
                .build();
        byte[] message = objectMapper.writeValueAsBytes(envelope);

        consumer.handleSubscriptionEvent(message);

        verify(auditService, never()).recordFromPlatformEvent(any(), any(), any(), any());
    }

    @Test
    @DisplayName("invalid JSON logs warning and does not throw")
    void invalidJson_logsWarning() {
        byte[] message = "{invalid json}".getBytes();

        consumer.handleSubscriptionEvent(message);

        verify(auditService, never()).recordFromPlatformEvent(any(), any(), any(), any());
    }
}
