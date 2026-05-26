package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.subscription.application.dto.UsageSummary;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.domain.Usage;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.IdentityClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.NotificationClient;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.subscription.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.WebhookClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.UsageIdempotencyRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.UsageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionApplicationServiceUnitTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private UsageRepository usageRepository;

    @Mock
    private UsageIdempotencyRepository usageIdempotencyRepository;

    @Mock
    private InvoiceService invoiceService;

    @Mock
    private BotCatalogClient botCatalogClient;

    @Mock
    private IdentityClient identityClient;

    @Mock
    private NotificationClient notificationClient;

    @Mock
    private AuditClient auditClient;

    @Mock
    private WebhookClient webhookClient;

    @Mock
    private PlatformEventPublisher platformEventPublisher;

    @InjectMocks
    private SubscriptionApplicationService service;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setUp() {
        lenient().when(botCatalogClient.getBotCountByUserId(any())).thenReturn(0);
        lenient().when(botCatalogClient.getBotsByUserId(any())).thenReturn(List.of());
    }

    @Test
    void getBotLimit_returnsPlanLimit() {
        assertThat(service.getBotLimit(SubscriptionPlan.FREE)).isEqualTo(1);
        assertThat(service.getBotLimit(SubscriptionPlan.ENTERPRISE)).isEqualTo(-1);
    }

    @Test
    void getMessageLimit_returnsPlanLimit() {
        assertThat(service.getMessageLimit(SubscriptionPlan.FREE)).isEqualTo(100);
        assertThat(service.getMessageLimit(SubscriptionPlan.ENTERPRISE)).isEqualTo(-1);
    }

    @Test
    void getActiveSubscription_whenNoSubscription_returnsEmpty() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        assertThat(service.getActiveSubscription(USER_ID)).isEmpty();
    }

    @Test
    void getActiveSubscription_whenExpired_returnsEmpty() {
        Subscription expired = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .endDate(LocalDateTime.now().minusDays(1))
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(expired));
        assertThat(service.getActiveSubscription(USER_ID)).isEmpty();
    }

    @Test
    void getActiveSubscription_whenActive_returnsSubscription() {
        Subscription active = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .endDate(null)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(active));
        assertThat(service.getActiveSubscription(USER_ID)).contains(active);
    }

    @Test
    void canCreateBot_whenNoSubscription_returnsFalse() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        assertThat(service.canCreateBot(USER_ID, 0)).isFalse();
    }

    @Test
    void canCreateBot_whenUnderLimit_returnsTrue() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        assertThat(service.canCreateBot(USER_ID, 1)).isTrue();
    }

    @Test
    void canCreateBot_whenAtLimit_returnsFalse() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        assertThat(service.canCreateBot(USER_ID, 3)).isFalse();
    }

    @Test
    void canCreateBot_whenEnterprise_returnsTrue() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.ENTERPRISE)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        assertThat(service.canCreateBot(USER_ID, 100)).isTrue();
    }

    @Test
    void getCurrentMessageCount_whenNoUsage_returnsZero() {
        YearMonth current = YearMonth.now();
        when(usageRepository.getMessageCountForPeriod(USER_ID, current.getYear(), current.getMonthValue())).thenReturn(null);
        assertThat(service.getCurrentMessageCount(USER_ID)).isEqualTo(0);
    }

    @Test
    void getCurrentMessageCount_whenHasUsage_returnsCount() {
        YearMonth current = YearMonth.now();
        when(usageRepository.getMessageCountForPeriod(USER_ID, current.getYear(), current.getMonthValue())).thenReturn(50);
        assertThat(service.getCurrentMessageCount(USER_ID)).isEqualTo(50);
    }

    @Test
    void changePlan_whenNoSubscription_throws() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.changePlan(USER_ID, SubscriptionPlan.PROFESSIONAL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no tiene una suscripción activa");
    }

    @Test
    void cancelSubscription_whenNoSubscription_throws() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.cancelSubscription(USER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no tiene una suscripción activa");
    }

    // ---------- createInitialSubscription ----------
    @Test
    void createInitialSubscription_givenNoExisting_whenCreate_thenSavesNewTrialSubscription() {
        // Given
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        Subscription saved = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(14))
                .build();
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(saved);

        // When
        Subscription result = service.createInitialSubscription(USER_ID);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getPlan()).isEqualTo(SubscriptionPlan.FREE);
        assertThat(result.getStatus()).isEqualTo(SubscriptionStatus.TRIAL);
        verify(subscriptionRepository).save(any(Subscription.class));
    }

    @Test
    void createInitialSubscription_givenExisting_whenCreate_thenReturnsExisting() {
        // Given
        Subscription existing = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existing));

        // When
        Subscription result = service.createInitialSubscription(USER_ID);

        // Then
        assertThat(result).isSameAs(existing);
        verify(subscriptionRepository, never()).save(any());
    }

    // ---------- getUserSubscriptions ----------
    @Test
    void getUserSubscriptions_givenUserId_whenCall_thenReturnsListFromRepository() {
        // Given
        List<Subscription> list = List.of(
                Subscription.builder().userId(USER_ID).plan(SubscriptionPlan.FREE).build()
        );
        when(subscriptionRepository.findAllByUserId(USER_ID)).thenReturn(list);

        // When
        List<Subscription> result = service.getUserSubscriptions(USER_ID);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPlan()).isEqualTo(SubscriptionPlan.FREE);
        verify(subscriptionRepository).findAllByUserId(USER_ID);
    }

    // ---------- subscribeToPlan ----------
    @Test
    void subscribeToPlan_givenNoExisting_whenSubscribe_thenSavesNewActiveSubscription() {
        // Given
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        Subscription saved = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(saved);

        // When
        Subscription result = service.subscribeToPlan(USER_ID, SubscriptionPlan.STARTER);

        // Then
        assertThat(result).isNotNull();
        verify(subscriptionRepository).save(any(Subscription.class));
    }

    @Test
    void subscribeToPlan_givenExisting_whenSubscribe_thenUpdatesAndSaves() {
        // Given
        Subscription existing = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existing));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Subscription result = service.subscribeToPlan(USER_ID, SubscriptionPlan.PROFESSIONAL);

        // Then
        assertThat(result.getPlan()).isEqualTo(SubscriptionPlan.PROFESSIONAL);
        assertThat(result.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        verify(subscriptionRepository).save(existing);
    }

    // ---------- changePlan (éxito) ----------
    @Test
    void changePlan_givenActiveSubscription_whenChangePlan_thenSavesAndCallsAuditAndWebhook() {
        // Given
        Subscription sub = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Subscription result = service.changePlan(USER_ID, SubscriptionPlan.PROFESSIONAL);

        // Then
        assertThat(result.getPlan()).isEqualTo(SubscriptionPlan.PROFESSIONAL);
        verify(subscriptionRepository).save(sub);
        verify(auditClient).record(eq(USER_ID), eq("change_plan"), eq("subscription"), eq(null), any(String.class));
        verify(webhookClient).dispatch(eq(USER_ID), eq("plan_upgraded"), any(Map.class));
        verify(platformEventPublisher).publish(eq(EventType.SUBSCRIPTION_UPDATED), eq(USER_ID), argThat(m -> "PROFESSIONAL".equals(m.get("plan")) && m.containsKey("status")));
    }

    @Test
    void changePlan_givenInactiveSubscription_throws() {
        // Given
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.CANCELLED)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));

        // When / Then
        assertThatThrownBy(() -> service.changePlan(USER_ID, SubscriptionPlan.PROFESSIONAL))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no está activa");
    }

    // ---------- cancelSubscription (éxito) ----------
    @Test
    void cancelSubscription_givenActiveSubscription_whenCancel_thenSetsCancelledAndSaves() {
        // Given
        Subscription sub = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(i -> i.getArgument(0));

        // When
        Subscription result = service.cancelSubscription(USER_ID);

        // Then
        assertThat(result.getStatus()).isEqualTo(SubscriptionStatus.CANCELLED);
        verify(subscriptionRepository).save(sub);
        verify(platformEventPublisher).publish(eq(EventType.SUBSCRIPTION_UPDATED), eq(USER_ID), argThat(m -> m.containsKey("plan") && "CANCELLED".equals(m.get("status"))));
    }

    // ---------- getBotCountForUser ----------
    @Test
    void getBotCountForUser_givenNullUserId_returnsZero() {
        // When
        int result = service.getBotCountForUser(null);
        // Then
        assertThat(result).isEqualTo(0);
        verify(botCatalogClient, never()).getBotCountByUserId(any());
    }

    @Test
    void getBotCountForUser_givenUserId_returnsCountFromClient() {
        // Given
        when(botCatalogClient.getBotCountByUserId(USER_ID)).thenReturn(2);
        // When
        int result = service.getBotCountForUser(USER_ID);
        // Then
        assertThat(result).isEqualTo(2);
        verify(botCatalogClient).getBotCountByUserId(USER_ID);
    }

    // ---------- getBotsByUserId ----------
    @Test
    void getBotsByUserId_givenNullUserId_returnsEmptyList() {
        // When
        List<Map<String, Object>> result = service.getBotsByUserId(null);
        // Then
        assertThat(result).isEmpty();
        verify(botCatalogClient, never()).getBotsByUserId(any());
    }

    @Test
    void getBotsByUserId_givenUserId_returnsListFromClient() {
        // Given
        List<Map<String, Object>> bots = List.of(Map.of("id", "bot-1", "name", "Bot1"));
        when(botCatalogClient.getBotsByUserId(USER_ID)).thenReturn(bots);
        // When
        List<Map<String, Object>> result = service.getBotsByUserId(USER_ID);
        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("id")).isEqualTo("bot-1");
        verify(botCatalogClient).getBotsByUserId(USER_ID);
    }

    // ---------- canProcessMessage ----------
    @Test
    void canProcessMessage_givenNoSubscription_returnsFalse() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        assertThat(service.canProcessMessage(USER_ID)).isFalse();
    }

    @Test
    void canProcessMessage_givenUnderLimit_returnsTrue() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        when(usageRepository.getMessageCountForPeriod(eq(USER_ID), anyInt(), anyInt())).thenReturn(10);
        assertThat(service.canProcessMessage(USER_ID)).isTrue();
    }

    @Test
    void canProcessMessage_givenAtLimit_returnsFalse() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        // STARTER limit = 1000, at limit
        when(usageRepository.getMessageCountForPeriod(eq(USER_ID), anyInt(), anyInt())).thenReturn(1000);
        assertThat(service.canProcessMessage(USER_ID)).isFalse();
    }

    @Test
    void canProcessMessage_givenEnterprise_returnsTrue() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.ENTERPRISE)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        assertThat(service.canProcessMessage(USER_ID)).isTrue();
    }

    // ---------- getUsagePercentage ----------
    @Test
    void getUsagePercentage_givenNoSubscription_returnsZero() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        assertThat(service.getUsagePercentage(USER_ID)).isEqualTo(0.0);
    }

    @Test
    void getUsagePercentage_givenSubscriptionWithLimit_returnsPercentage() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        when(usageRepository.getMessageCountForPeriod(eq(USER_ID), anyInt(), anyInt())).thenReturn(500);
        // STARTER limit = 1000, 500/1000 = 50%
        assertThat(service.getUsagePercentage(USER_ID)).isEqualTo(50.0);
    }

    @Test
    void getUsagePercentage_givenUnlimitedPlan_returnsMinusOne() {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.ENTERPRISE)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        assertThat(service.getUsagePercentage(USER_ID)).isEqualTo(-1.0);
    }

    // ---------- getUsageSummary ----------
    @Test
    void getUsageSummary_givenUserWithSubscription_returnsSummaryWithPlanAndLimits() {
        // Given
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        when(usageRepository.getMessageCountForPeriod(eq(USER_ID), anyInt(), anyInt())).thenReturn(100);
        when(botCatalogClient.getBotCountByUserId(USER_ID)).thenReturn(2);
        when(botCatalogClient.getBotsByUserId(USER_ID)).thenReturn(List.of(Map.of("id", "b1")));

        // When
        UsageSummary result = service.getUsageSummary(USER_ID);

        // Then
        assertThat(result.getCurrentCount()).isEqualTo(100);
        assertThat(result.getBotCount()).isEqualTo(2);
        assertThat(result.getMessageLimit()).isEqualTo(1000); // STARTER
        assertThat(result.getBotLimit()).isEqualTo(3);
        assertThat(result.getPlan()).isEqualTo("STARTER");
        assertThat(result.getByBot()).hasSize(1);
        assertThat(result.getByApiKey()).isEmpty();
    }

    @Test
    void getUsageSummary_givenUserWithoutSubscription_returnsSummaryWithNONEPlan() {
        // Given
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        when(usageRepository.getMessageCountForPeriod(eq(USER_ID), anyInt(), anyInt())).thenReturn(0);
        when(botCatalogClient.getBotCountByUserId(USER_ID)).thenReturn(0);
        when(botCatalogClient.getBotsByUserId(USER_ID)).thenReturn(List.of());

        // When
        UsageSummary result = service.getUsageSummary(USER_ID);

        // Then
        assertThat(result.getPlan()).isEqualTo("NONE");
        assertThat(result.getMessageLimit()).isEqualTo(0);
        assertThat(result.getBotLimit()).isEqualTo(0);
        assertThat(result.getCurrentCount()).isEqualTo(0);
    }

    // ---------- activateSubscriptionAfterPayment ----------
    @Test
    void activateSubscriptionAfterPayment_givenNoExisting_whenActivate_thenCreatesNewAndCallsInvoiceAndNotification() {
        // Given
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
        Subscription saved = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(saved);
        IdentityClient.UserInfo userInfo = new IdentityClient.UserInfo();
        userInfo.email = "u@test.com";
        userInfo.name = "User";
        when(identityClient.getUserById(USER_ID)).thenReturn(userInfo);

        // When
        Subscription result = service.activateSubscriptionAfterPayment(USER_ID, SubscriptionPlan.STARTER, "mp-123");

        // Then
        assertThat(result).isNotNull();
        verify(subscriptionRepository).save(any(Subscription.class));
        verify(invoiceService).ensureInvoiceForPayment(USER_ID, SubscriptionPlan.STARTER);
        verify(notificationClient).sendSubscriptionActivated("u@test.com", "User", "STARTER");
        verify(webhookClient).dispatch(eq(USER_ID), eq("plan_upgraded"), any(Map.class));
        verify(platformEventPublisher).publish(eq(EventType.SUBSCRIPTION_UPDATED), eq(USER_ID), argThat(m -> "STARTER".equals(m.get("plan")) && "ACTIVE".equals(m.get("status"))));
    }

    @Test
    void activateSubscriptionAfterPayment_givenSamePaymentAlreadyApplied_whenActivate_thenReturnsExistingWithoutDuplicateCalls() {
        // Given
        Subscription existing = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .externalSubscriptionId("mp-123")
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(existing));

        // When
        Subscription result = service.activateSubscriptionAfterPayment(USER_ID, SubscriptionPlan.STARTER, "mp-123");

        // Then
        assertThat(result).isSameAs(existing);
        verify(subscriptionRepository, never()).save(any());
        verify(invoiceService, never()).ensureInvoiceForPayment(any(), any());
    }

    // ---------- handleFailedPayment ----------
    @Test
    void handleFailedPayment_givenActiveSubscription_whenHandle_thenSetsPastDueAndNotifies() {
        // Given
        Subscription sub = Subscription.builder()
                .id(1L)
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .build();
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.of(sub));
        when(subscriptionRepository.save(any(Subscription.class))).thenAnswer(i -> i.getArgument(0));
        IdentityClient.UserInfo userInfo = new IdentityClient.UserInfo();
        userInfo.email = "u@test.com";
        userInfo.name = "User";
        when(identityClient.getUserById(USER_ID)).thenReturn(userInfo);

        // When
        service.handleFailedPayment(USER_ID, "mp-456");

        // Then
        assertThat(sub.getStatus()).isEqualTo(SubscriptionStatus.PAST_DUE);
        verify(subscriptionRepository).save(sub);
        verify(notificationClient).sendPaymentFailed("u@test.com", "User", "STARTER");
        verify(webhookClient).dispatch(eq(USER_ID), eq("payment_failed"), any(Map.class));
    }

    @Test
    void handleFailedPayment_givenNoSubscription_whenHandle_thenDoesNothing() {
        when(subscriptionRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

        service.handleFailedPayment(USER_ID, "mp-456");

        verify(subscriptionRepository, never()).save(any());
        verify(notificationClient, never()).sendPaymentFailed(any(), any(), any());
        verify(webhookClient, never()).dispatch(any(), any(), any());
    }
}
