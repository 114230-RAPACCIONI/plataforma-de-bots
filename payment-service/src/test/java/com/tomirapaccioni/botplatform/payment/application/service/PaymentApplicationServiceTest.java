package com.tomirapaccioni.botplatform.payment.application.service;

import com.tomirapaccioni.botplatform.payment.application.dto.CreatePreferenceResult;
import com.tomirapaccioni.botplatform.payment.application.dto.MeResponseDTO;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.payment.infrastructure.identity.IdentityClient;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoClient;
import com.tomirapaccioni.botplatform.payment.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago.MercadoPagoWebhookValidator;
import com.tomirapaccioni.botplatform.payment.infrastructure.subscription.SubscriptionClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentApplicationServiceTest {

    @Mock
    private MercadoPagoClient mercadoPagoClient;
    @Mock
    private MercadoPagoWebhookValidator webhookValidator;
    @Mock
    private IdentityClient identityClient;
    @Mock
    private SubscriptionClient subscriptionClient;
    @Mock
    private PlatformEventPublisher platformEventPublisher;

    @InjectMocks
    private PaymentApplicationService service;

    private static final Long USER_ID = 1L;
    private static final String BEARER_TOKEN = "Bearer token123";
    private static final String EMAIL = "user@test.com";

    @Test
    void createPreference_planFree_throws() {
        assertThatThrownBy(() -> service.createPreference(USER_ID, SubscriptionPlan.FREE, "", BEARER_TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El plan FREE no requiere pago");
        verifyNoInteractions(identityClient, mercadoPagoClient);
    }

    @Test
    void createPreference_identityReturnsNull_throws() {
        when(identityClient.getMe(BEARER_TOKEN)).thenReturn(null);
        assertThatThrownBy(() -> service.createPreference(USER_ID, SubscriptionPlan.STARTER, "", BEARER_TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No se pudo obtener el email del usuario");
        verify(identityClient).getMe(BEARER_TOKEN);
        verifyNoInteractions(mercadoPagoClient);
    }

    @Test
    void createPreference_identityReturnsEmptyEmail_throws() {
        when(identityClient.getMe(BEARER_TOKEN)).thenReturn(meResponse(USER_ID, ""));
        assertThatThrownBy(() -> service.createPreference(USER_ID, SubscriptionPlan.STARTER, "", BEARER_TOKEN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No se pudo obtener el email del usuario");
    }

    @Test
    void createPreference_validParams_returnsResult() {
        when(identityClient.getMe(BEARER_TOKEN)).thenReturn(meResponse(USER_ID, EMAIL));
        when(mercadoPagoClient.createPreapproval(eq(USER_ID), eq(SubscriptionPlan.STARTER), eq(EMAIL), isNull()))
                .thenReturn("https://mp.init/point");

        CreatePreferenceResult result = service.createPreference(USER_ID, SubscriptionPlan.STARTER, "", BEARER_TOKEN);

        assertThat(result).isNotNull();
        assertThat(result.getPreferenceUrl()).isEqualTo("https://mp.init/point");
        assertThat(result.getPlan()).isEqualTo("STARTER");
        assertThat(result.getAmount()).isEqualTo("29.00");
        assertThat(result.getCurrency()).isEqualTo("ARS");
    }

    @Test
    void createPreference_withBackUrl_passesToClient() {
        when(identityClient.getMe(BEARER_TOKEN)).thenReturn(meResponse(USER_ID, EMAIL));
        when(mercadoPagoClient.createPreapproval(eq(USER_ID), eq(SubscriptionPlan.PROFESSIONAL), eq(EMAIL), eq("https://app.com/callback")))
                .thenReturn("https://mp.init/point");

        CreatePreferenceResult result = service.createPreference(USER_ID, SubscriptionPlan.PROFESSIONAL, "https://app.com/callback", BEARER_TOKEN);

        assertThat(result.getPreferenceUrl()).isEqualTo("https://mp.init/point");
    }

    @Test
    void processWebhook_invalidPayloadMissingType_returnsError() {
        Map<String, Object> payload = Map.of("data", Map.of("id", "123"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");
        assertThat(result.get("status")).isEqualTo("error");
        assertThat(result.get("message")).isEqualTo("Invalid webhook payload");
        verifyNoInteractions(webhookValidator, mercadoPagoClient, subscriptionClient);
    }

    @Test
    void processWebhook_invalidSignature_returnsError() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(false);
        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "123"));

        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("error");
        assertThat(result.get("message")).isEqualTo("Invalid webhook signature");
        verifyNoInteractions(mercadoPagoClient, subscriptionClient);
    }

    @Test
    void processWebhook_subscriptionPreapproval_processes() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPreapprovalExternalReference("pre123")).thenReturn("user_1_plan_STARTER");
        when(subscriptionClient.onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre123")).thenReturn(true);

        Map<String, Object> payload = Map.of("type", "subscription_preapproval", "data", Map.of("id", "pre123"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verify(subscriptionClient).onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre123");
        verify(platformEventPublisher).publish(eq(EventType.PAYMENT_APPROVED), eq(1L), argThat(m -> "STARTER".equals(m.get("plan")) && "pre123".equals(m.get("externalPaymentId"))));
    }

    @Test
    void processWebhook_paymentCompleted_notifiesApproved() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay123")).thenReturn(
                TransactionDTO.builder().transactionId("pay123").status("COMPLETED").build());
        when(mercadoPagoClient.getPaymentMetadata("pay123"))
                .thenReturn(Map.of("user_id", 1L, "plan", "STARTER"));
        when(subscriptionClient.onPaymentApproved(1L, SubscriptionPlan.STARTER, "pay123")).thenReturn(true);

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay123"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verify(subscriptionClient).onPaymentApproved(1L, SubscriptionPlan.STARTER, "pay123");
        verify(platformEventPublisher).publish(eq(EventType.PAYMENT_APPROVED), eq(1L), argThat(m -> "STARTER".equals(m.get("plan")) && "pay123".equals(m.get("externalPaymentId"))));
    }

    @Test
    void processWebhook_paymentFailed_notifiesFailed() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay456")).thenReturn(
                TransactionDTO.builder().transactionId("pay456").status("FAILED").build());
        when(mercadoPagoClient.getPaymentMetadata("pay456"))
                .thenReturn(Map.of("user_id", "2", "plan", "PROFESSIONAL"));
        when(subscriptionClient.onPaymentFailed(2L, "pay456")).thenReturn(true);

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay456"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verify(subscriptionClient).onPaymentFailed(2L, "pay456");
        verify(platformEventPublisher).publish(eq(EventType.PAYMENT_FAILED), eq(2L), argThat(m -> "pay456".equals(m.get("externalPaymentId"))));
    }

    @Test
    void processWebhook_paymentRejected_notifiesFailed() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay789")).thenReturn(
                TransactionDTO.builder().transactionId("pay789").status("REJECTED").build());
        when(mercadoPagoClient.getPaymentMetadata("pay789"))
                .thenReturn(Map.of("user_id", 3L, "plan", "ENTERPRISE"));
        when(subscriptionClient.onPaymentFailed(3L, "pay789")).thenReturn(true);

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay789"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verify(subscriptionClient).onPaymentFailed(3L, "pay789");
        verify(platformEventPublisher).publish(eq(EventType.PAYMENT_FAILED), eq(3L), any());
    }

    @Test
    void processWebhook_paymentNullDataId_returnsErrorInvalidPayload() {
        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of());
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("error");
        assertThat(result.get("message")).isEqualTo("Invalid webhook payload");
        verifyNoInteractions(webhookValidator, mercadoPagoClient, subscriptionClient);
    }

    @Test
    void processWebhook_paymentGetStatusReturnsNull_returnsOk() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay999")).thenReturn(null);

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay999"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void processWebhook_paymentMetadataEmpty_doesNotNotify() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(
                TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build());
        when(mercadoPagoClient.getPaymentMetadata("pay1")).thenReturn(Map.of());

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay1"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void processWebhook_paymentUnknown_returnsOkNoNotification() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay789")).thenReturn(
                TransactionDTO.builder().transactionId("pay789").status("PENDING").build());
        when(mercadoPagoClient.getPaymentMetadata("pay789"))
                .thenReturn(Map.of("user_id", 1L, "plan", "STARTER"));

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay789"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void processCallback_withPreapprovalId_processes() {
        when(mercadoPagoClient.getPreapprovalExternalReference("pre1")).thenReturn("user_1_plan_STARTER");
        when(subscriptionClient.onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre1")).thenReturn(true);

        service.processCallback("pre1", null);

        verify(subscriptionClient).onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre1");
    }

    @Test
    void processCallback_withPaymentId_processes() {
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(
                TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build());
        when(mercadoPagoClient.getPaymentMetadata("pay1"))
                .thenReturn(Map.of("user_id", 1L, "plan", "STARTER"));
        when(subscriptionClient.onPaymentApproved(1L, SubscriptionPlan.STARTER, "pay1")).thenReturn(true);

        service.processCallback(null, "pay1");

        verify(subscriptionClient).onPaymentApproved(1L, SubscriptionPlan.STARTER, "pay1");
    }

    @Test
    void processCallback_bothNull_doesNothing() {
        service.processCallback(null, null);
        verifyNoInteractions(mercadoPagoClient, subscriptionClient);
    }

    @Test
    void processCallback_paymentIdButStatusNull_doesNothing() {
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(null);

        service.processCallback(null, "pay1");

        verify(mercadoPagoClient).getPaymentStatus("pay1");
        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void getPaymentStatus_metadataUserIdInvalid_returnsNull() {
        TransactionDTO tx = TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build();
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(tx);
        when(mercadoPagoClient.getPaymentMetadata("pay1")).thenReturn(Map.of("user_id", "not-a-number", "plan", "STARTER"));

        TransactionDTO result = service.getPaymentStatus("pay1", USER_ID);

        assertThat(result).isNull();
    }

    @Test
    void getPaymentStatus_paymentNotFound_returnsNull() {
        when(mercadoPagoClient.getPaymentStatus("pay999")).thenReturn(null);

        TransactionDTO result = service.getPaymentStatus("pay999", USER_ID);

        assertThat(result).isNull();
    }

    @Test
    void getPaymentStatus_currentUserIdNull_returnsTx() {
        TransactionDTO tx = TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build();
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(tx);

        TransactionDTO result = service.getPaymentStatus("pay1", null);

        assertThat(result).isEqualTo(tx);
        verify(mercadoPagoClient, never()).getPaymentMetadata(any());
    }

    @Test
    void getPaymentStatus_metadataUserIdMismatch_returnsNull() {
        TransactionDTO tx = TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build();
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(tx);
        when(mercadoPagoClient.getPaymentMetadata("pay1")).thenReturn(Map.of("user_id", 999L));

        TransactionDTO result = service.getPaymentStatus("pay1", USER_ID);

        assertThat(result).isNull();
    }

    @Test
    void getPaymentStatus_metadataUserIdMatch_returnsTx() {
        TransactionDTO tx = TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build();
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(tx);
        when(mercadoPagoClient.getPaymentMetadata("pay1")).thenReturn(Map.of("user_id", 1L));

        TransactionDTO result = service.getPaymentStatus("pay1", USER_ID);

        assertThat(result).isEqualTo(tx);
    }

    @Test
    void getPaymentStatus_metadataWithoutUserId_returnsTx() {
        TransactionDTO tx = TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build();
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(tx);
        when(mercadoPagoClient.getPaymentMetadata("pay1")).thenReturn(Map.of("plan", "STARTER"));

        TransactionDTO result = service.getPaymentStatus("pay1", USER_ID);

        assertThat(result).isEqualTo(tx);
    }

    @Test
    void isConfigured_delegatesToClient() {
        when(mercadoPagoClient.isConfigured()).thenReturn(true);
        assertThat(service.isConfigured()).isTrue();

        when(mercadoPagoClient.isConfigured()).thenReturn(false);
        assertThat(service.isConfigured()).isFalse();
    }

    @Test
    void processSubscriptionNotification_invalidExternalRef_doesNotCallSubscription() {
        when(mercadoPagoClient.getPreapprovalExternalReference("pre1")).thenReturn("invalid_ref");

        ReflectionTestUtils.invokeMethod(service, "processSubscriptionNotification", "pre1");

        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void processSubscriptionNotification_validExternalRef_callsOnPaymentApproved() {
        when(mercadoPagoClient.getPreapprovalExternalReference("pre1")).thenReturn("user_1_plan_STARTER");
        when(subscriptionClient.onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre1")).thenReturn(true);

        ReflectionTestUtils.invokeMethod(service, "processSubscriptionNotification", "pre1");

        verify(subscriptionClient).onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre1");
    }

    @Test
    void processSubscriptionNotification_invalidPlan_doesNotCallSubscription() {
        when(mercadoPagoClient.getPreapprovalExternalReference("pre1")).thenReturn("user_1_plan_INVALID");

        ReflectionTestUtils.invokeMethod(service, "processSubscriptionNotification", "pre1");

        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void processSubscriptionNotification_malformedExternalRefParts_doesNotCallSubscription() {
        when(mercadoPagoClient.getPreapprovalExternalReference("pre1")).thenReturn("user_1_only");

        ReflectionTestUtils.invokeMethod(service, "processSubscriptionNotification", "pre1");

        verifyNoInteractions(subscriptionClient);
    }

    @Test
    void processSubscriptionNotification_subscriptionClientThrows_logsAndDoesNotPropagate() {
        when(mercadoPagoClient.getPreapprovalExternalReference("pre1")).thenReturn("user_1_plan_STARTER");
        when(subscriptionClient.onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre1"))
                .thenThrow(new RuntimeException("Subscription service unavailable"));

        ReflectionTestUtils.invokeMethod(service, "processSubscriptionNotification", "pre1");

        verify(subscriptionClient).onPaymentApproved(1L, SubscriptionPlan.STARTER, "pre1");
    }

    @Test
    void processWebhook_paymentMetadataIncomplete_doesNotNotify() {
        when(webhookValidator.validate(any(), any(), any())).thenReturn(true);
        when(mercadoPagoClient.getPaymentStatus("pay1")).thenReturn(
                TransactionDTO.builder().transactionId("pay1").status("COMPLETED").build());
        when(mercadoPagoClient.getPaymentMetadata("pay1")).thenReturn(Map.of("user_id", 1L));

        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "pay1"));
        Map<String, String> result = service.processWebhook(payload, "sig", "req-id");

        assertThat(result.get("status")).isEqualTo("ok");
        verifyNoInteractions(subscriptionClient);
    }

    private static MeResponseDTO meResponse(Long userId, String email) {
        MeResponseDTO dto = new MeResponseDTO();
        dto.setUserId(userId);
        dto.setEmail(email);
        return dto;
    }
}
