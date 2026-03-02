package com.tomirapaccioni.botplatform.subscription.application.service;

import com.tomirapaccioni.botplatform.subscription.SubscriptionServiceApplication;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.domain.Usage;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.IdentityClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.NotificationClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.integration.WebhookClient;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.UsageIdempotencyRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.UsageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SubscriptionServiceApplication.class)
@ActiveProfiles("test")
@SuppressWarnings("unused") // Mocks inyectados por Spring, no se referencian en el test
class SubscriptionApplicationServiceRecordMessageTest {

    @Autowired
    private SubscriptionApplicationService service;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private UsageRepository usageRepository;

    @Autowired
    private UsageIdempotencyRepository usageIdempotencyRepository;

    @MockitoBean
    private BotCatalogClient botCatalogClient;

    @MockitoBean
    private IdentityClient identityClient;

    @MockitoBean
    private NotificationClient notificationClient;

    @MockitoBean
    private AuditClient auditClient;

    @MockitoBean
    private WebhookClient webhookClient;

    private static final Long USER_ID = 1L;

    @BeforeEach
    void setUp() {
        usageIdempotencyRepository.deleteAll();
        usageRepository.deleteAll();
        subscriptionRepository.deleteAll();
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .nextBillingDate(LocalDateTime.now().plusMonths(1))
                .build();
        subscriptionRepository.save(sub);
    }

    @Test
    void recordMessage_sinIdempotencyKey_incrementaCadaVez() {
        Usage u1 = service.recordMessage(USER_ID);
        Usage u2 = service.recordMessage(USER_ID);
        assertThat(u1.getMessageCount()).isEqualTo(1);
        assertThat(u2.getMessageCount()).isEqualTo(2);
    }

    @Test
    void recordMessage_conIdempotencyKey_mismaClaveNoIncrementa() {
        String key = "idem-key-123";
        Usage u1 = service.recordMessage(USER_ID, key);
        Usage u2 = service.recordMessage(USER_ID, key);
        assertThat(u1.getMessageCount()).isEqualTo(1);
        assertThat(u2.getMessageCount()).isEqualTo(1);
    }

    @Test
    void recordMessage_conIdempotencyKey_distintasClavesIncrementa() {
        Usage u1 = service.recordMessage(USER_ID, "key-1");
        Usage u2 = service.recordMessage(USER_ID, "key-2");
        assertThat(u1.getMessageCount()).isEqualTo(1);
        assertThat(u2.getMessageCount()).isEqualTo(2);
    }
}
