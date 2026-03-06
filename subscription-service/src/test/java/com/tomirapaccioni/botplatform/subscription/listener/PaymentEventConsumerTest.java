package com.tomirapaccioni.botplatform.subscription.listener;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.PlatformEventEnvelope;
import com.tomirapaccioni.botplatform.subscription.application.service.SubscriptionApplicationService;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentEventConsumerTest {

    @Mock
    private SubscriptionApplicationService subscriptionApplicationService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private PaymentEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new PaymentEventConsumer(subscriptionApplicationService, objectMapper);
    }

    @Test
    @DisplayName("GIVEN payment.approved with valid payload WHEN handlePaymentEvent THEN activates subscription")
    void givenPaymentApproved_whenHandlePaymentEvent_thenActivatesSubscription() throws Exception {
        // Given
        Subscription sub = Subscription.builder().id(1L).userId(1L).plan(SubscriptionPlan.STARTER).status(SubscriptionStatus.ACTIVE).build();
        when(subscriptionApplicationService.activateSubscriptionAfterPayment(eq(1L), eq(SubscriptionPlan.STARTER), eq("mp-123")))
                .thenReturn(sub);

        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-1")
                .eventType("payment.approved")
                .userId(1L)
                .payload(Map.of(
                        EventPayloadKeys.PLAN, "STARTER",
                        EventPayloadKeys.EXTERNAL_PAYMENT_ID, "mp-123"))
                .build();
        String messageBody = objectMapper.writeValueAsString(envelope);

        // When
        consumer.handlePaymentEvent(messageBody);

        // Then
        verify(subscriptionApplicationService).activateSubscriptionAfterPayment(1L, SubscriptionPlan.STARTER, "mp-123");
    }

    @Test
    @DisplayName("GIVEN payment.failed WHEN handlePaymentEvent THEN calls handleFailedPayment")
    void givenPaymentFailed_whenHandlePaymentEvent_thenCallsHandleFailedPayment() throws Exception {
        // Given
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-2")
                .eventType("payment.failed")
                .userId(2L)
                .payload(Map.of(EventPayloadKeys.EXTERNAL_PAYMENT_ID, "mp-fail-1"))
                .build();
        String messageBody = objectMapper.writeValueAsString(envelope);

        // When
        consumer.handlePaymentEvent(messageBody);

        // Then
        verify(subscriptionApplicationService).handleFailedPayment(2L, "mp-fail-1");
    }

    @Test
    @DisplayName("GIVEN envelope with null userId WHEN handlePaymentEvent THEN does nothing")
    void givenNullUserId_whenHandlePaymentEvent_thenDoesNothing() throws Exception {
        // Given
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-3")
                .eventType("payment.approved")
                .userId(null)
                .payload(Map.of(EventPayloadKeys.PLAN, "STARTER", EventPayloadKeys.EXTERNAL_PAYMENT_ID, "mp-1"))
                .build();
        String messageBody = objectMapper.writeValueAsString(envelope);

        // When
        consumer.handlePaymentEvent(messageBody);

        // Then
        verify(subscriptionApplicationService, never()).activateSubscriptionAfterPayment(any(), any(), any());
        verify(subscriptionApplicationService, never()).handleFailedPayment(any(), any());
    }

    @Test
    @DisplayName("GIVEN payment.approved without plan WHEN handlePaymentEvent THEN does not activate")
    void givenPaymentApprovedWithoutPlan_whenHandlePaymentEvent_thenDoesNotActivate() throws Exception {
        // Given
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-4")
                .eventType("payment.approved")
                .userId(1L)
                .payload(Map.of(EventPayloadKeys.EXTERNAL_PAYMENT_ID, "mp-1"))
                .build();
        String messageBody = objectMapper.writeValueAsString(envelope);

        // When
        consumer.handlePaymentEvent(messageBody);

        // Then
        verify(subscriptionApplicationService, never()).activateSubscriptionAfterPayment(any(), any(), any());
    }

    @Test
    @DisplayName("GIVEN invalid JSON WHEN handlePaymentEvent THEN does not throw")
    void givenInvalidJson_whenHandlePaymentEvent_thenDoesNotThrow() {
        // When
        consumer.handlePaymentEvent("invalid-json");

        // Then
        verify(subscriptionApplicationService, never()).activateSubscriptionAfterPayment(any(), any(), any());
        verify(subscriptionApplicationService, never()).handleFailedPayment(any(), any());
    }

    @Test
    @DisplayName("GIVEN payment.failed with null externalPaymentId WHEN handlePaymentEvent THEN calls with empty string")
    void givenPaymentFailedWithNullExternalId_whenHandlePaymentEvent_thenCallsWithEmptyString() throws Exception {
        // Given
        PlatformEventEnvelope envelope = PlatformEventEnvelope.builder()
                .eventId("ev-5")
                .eventType("payment.failed")
                .userId(3L)
                .payload(Map.of())
                .build();
        String messageBody = objectMapper.writeValueAsString(envelope);

        // When
        consumer.handlePaymentEvent(messageBody);

        // Then
        verify(subscriptionApplicationService).handleFailedPayment(3L, "");
    }
}
