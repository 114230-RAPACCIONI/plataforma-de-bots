package com.tomirapaccioni.botplatform.subscription.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.subscription.SubscriptionServiceApplication;
import com.tomirapaccioni.botplatform.subscription.domain.Invoice;
import com.tomirapaccioni.botplatform.subscription.domain.InvoiceStatus;
import com.tomirapaccioni.botplatform.subscription.domain.Subscription;
import com.tomirapaccioni.botplatform.contracts.SubscriptionPlan;
import com.tomirapaccioni.botplatform.subscription.domain.SubscriptionStatus;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.InvoiceRepository;
import com.tomirapaccioni.botplatform.subscription.infrastructure.persistence.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SubscriptionServiceApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@SuppressWarnings("unused")
class SubscriptionControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.internal.key:}")
    private String internalKey;

    @MockitoBean
    private com.tomirapaccioni.botplatform.subscription.infrastructure.integration.BotCatalogClient botCatalogClient;

    @MockitoBean
    private com.tomirapaccioni.botplatform.subscription.infrastructure.integration.IdentityClient identityClient;

    @MockitoBean
    private com.tomirapaccioni.botplatform.subscription.infrastructure.integration.NotificationClient notificationClient;

    @MockitoBean
    private com.tomirapaccioni.botplatform.subscription.infrastructure.integration.AuditClient auditClient;

    @MockitoBean
    private com.tomirapaccioni.botplatform.subscription.infrastructure.integration.WebhookClient webhookClient;

    private static final Long USER_ID = 1L;

    private String internalKeyHeader() {
        return (internalKey != null && !internalKey.isBlank()) ? internalKey : "test-internal-key";
    }

    private ResultActions performWithAuth(MockMvc mockMvc, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request
                .header("X-Internal-Key", internalKeyHeader())
                .header("X-User-Id", String.valueOf(USER_ID)));
    }

    @BeforeEach
    void setUp() {
        subscriptionRepository.deleteAll();
        invoiceRepository.deleteAll();
    }

    @Test
    void getPlans_returnsAllPlans() throws Exception {
        mockMvc.perform(get("/api/subscriptions/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("FREE")))
                .andExpect(jsonPath("$", hasItem("STARTER")))
                .andExpect(jsonPath("$", hasItem("PROFESSIONAL")))
                .andExpect(jsonPath("$", hasItem("ENTERPRISE")));
    }

    @Test
    void internalCreateInitial_createsSubscription() throws Exception {
        mockMvc.perform(post("/api/internal/create-initial")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key")
                        .content(objectMapper.writeValueAsString(Map.of("userId", USER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.subscriptionId").exists());

        Subscription sub = subscriptionRepository.findByUserId(USER_ID).orElseThrow();
        assert sub.getPlan() == SubscriptionPlan.FREE;
        assert sub.getStatus() == SubscriptionStatus.TRIAL;
    }

    @Test
    void internalOnPaymentApproved_activatesSubscription() throws Exception {
        Subscription existing = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(14))
                .build();
        subscriptionRepository.save(existing);

        String key = internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key";
        mockMvc.perform(post("/api/internal/on-payment-approved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "userId", USER_ID,
                                "plan", "STARTER",
                                "externalPaymentId", "mp-123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.subscriptionId").exists());

        Subscription updated = subscriptionRepository.findByUserId(USER_ID).orElseThrow();
        assert updated.getPlan() == SubscriptionPlan.STARTER;
        assert updated.getStatus() == SubscriptionStatus.ACTIVE;
    }

    @Test
    void internalOnPaymentApproved_sameExternalPaymentIdTwice_idempotentAndStaysActive() throws Exception {
        Subscription existing = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(14))
                .build();
        subscriptionRepository.save(existing);

        String key = internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key";
        String body = objectMapper.writeValueAsString(Map.of(
                "userId", USER_ID,
                "plan", "STARTER",
                "externalPaymentId", "mp-idem-456"));

        mockMvc.perform(post("/api/internal/on-payment-approved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/internal/on-payment-approved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(body))
                .andExpect(status().isOk());

        Subscription updated = subscriptionRepository.findByUserId(USER_ID).orElseThrow();
        assert updated.getPlan() == SubscriptionPlan.STARTER;
        assert updated.getStatus() == SubscriptionStatus.ACTIVE;
        assert "mp-idem-456".equals(updated.getExternalSubscriptionId());
    }

    // ---------- Controller: endpoints que requieren auth (X-Internal-Key + X-User-Id) ----------
    @Test
    void getCurrent_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/subscriptions/current"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getCurrent_givenAuthAndNoSubscription_returns404() throws Exception {
        performWithAuth(mockMvc, get("/api/subscriptions/current"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getCurrent_givenAuthAndHasSubscription_returns200AndBody() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, get("/api/subscriptions/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("STARTER"))
                .andExpect(jsonPath("$.userId").value(USER_ID.intValue()));
    }

    @Test
    void getActive_givenUserIdParamAndAuth_returns200() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, get("/api/subscriptions/active").param("userId", String.valueOf(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("FREE"));
    }

    @Test
    void getActive_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/subscriptions/active").param("userId", "1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUsage_givenAuth_returns200WithUsageSummary() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, get("/api/subscriptions/usage").param("userId", String.valueOf(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("STARTER"))
                .andExpect(jsonPath("$.currentCount").exists())
                .andExpect(jsonPath("$.messageLimit").value(1000));
    }

    @Test
    void canCreateBot_givenAuth_returns200WithAllowed() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, get("/api/subscriptions/can-create-bot").param("userId", String.valueOf(USER_ID)).param("currentCount", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));
    }

    @Test
    void canProcessMessage_givenAuth_returns200() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, get("/api/subscriptions/can-process-message").param("userId", String.valueOf(USER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").exists());
    }

    @Test
    void subscribe_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(post("/api/subscriptions/subscribe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("plan", "STARTER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void subscribe_givenAuthAndValidPlan_returns200() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.TRIAL)
                .startDate(LocalDateTime.now())
                .endDate(LocalDateTime.now().plusDays(14))
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, post("/api/subscriptions/subscribe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("plan", "STARTER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("STARTER"));
    }

    @Test
    void cancel_givenAuth_returns200() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, post("/api/subscriptions/cancel"))
                .andExpect(status().isOk());

        Subscription updated = subscriptionRepository.findByUserId(USER_ID).orElseThrow();
        assert updated.getStatus() == SubscriptionStatus.CANCELLED;
    }

    @Test
    void getInvoices_givenAuth_returns200() throws Exception {
        performWithAuth(mockMvc, get("/api/subscriptions/invoices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void getInvoices_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/subscriptions/invoices"))
                .andExpect(status().isForbidden());
    }

    // ---------- upgrade ----------
    @Test
    void upgrade_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(post("/api/subscriptions/upgrade")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("plan", "PROFESSIONAL"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void upgrade_givenAuthAndValidPlan_returns200() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, post("/api/subscriptions/upgrade")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("plan", "PROFESSIONAL"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value("PROFESSIONAL"));
    }

    @Test
    void upgrade_givenAuthAndMissingPlan_returns400() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.FREE)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, post("/api/subscriptions/upgrade")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("plan required"));
    }

    // ---------- getInvoiceById ----------
    @Test
    void getInvoiceById_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/subscriptions/invoices/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getInvoiceById_givenAuthAndInvoiceExists_returns200AndBody() throws Exception {
        Invoice inv = Invoice.builder()
                .userId(USER_ID)
                .periodStart(LocalDate.now().withDayOfMonth(1))
                .periodEnd(LocalDate.now())
                .amount(BigDecimal.TEN)
                .currency("ARS")
                .status(InvoiceStatus.PAID)
                .createdAt(LocalDateTime.now())
                .build();
        inv = invoiceRepository.save(inv);

        performWithAuth(mockMvc, get("/api/subscriptions/invoices/" + inv.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inv.getId()))
                .andExpect(jsonPath("$.userId").value(USER_ID.intValue()));
    }

    @Test
    void getInvoiceById_givenAuthAndInvoiceNotFound_returns404() throws Exception {
        performWithAuth(mockMvc, get("/api/subscriptions/invoices/99999"))
                .andExpect(status().isNotFound());
    }

    // ---------- getInvoicePdf ----------
    @Test
    void getInvoicePdf_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/subscriptions/invoices/1/pdf"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getInvoicePdf_givenAuthAndInvoiceExists_returns200WithPdf() throws Exception {
        Invoice inv = Invoice.builder()
                .userId(USER_ID)
                .periodStart(LocalDate.now().withDayOfMonth(1))
                .periodEnd(LocalDate.now())
                .amount(BigDecimal.TEN)
                .currency("ARS")
                .status(InvoiceStatus.PAID)
                .createdAt(LocalDateTime.now())
                .build();
        inv = invoiceRepository.save(inv);

        performWithAuth(mockMvc, get("/api/subscriptions/invoices/" + inv.getId() + "/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("factura-" + inv.getId())));
    }

    @Test
    void getInvoicePdf_givenAuthAndInvoiceNotFound_returns404() throws Exception {
        performWithAuth(mockMvc, get("/api/subscriptions/invoices/99999/pdf"))
                .andExpect(status().isNotFound());
    }

    // ---------- recordMessage ----------
    @Test
    void recordMessage_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(post("/api/subscriptions/record-message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void recordMessage_givenAuth_returns200WithMessageCount() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, post("/api/subscriptions/record-message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageCount").exists())
                .andExpect(jsonPath("$.periodYear").exists())
                .andExpect(jsonPath("$.periodMonth").exists());
    }

    @Test
    void recordMessage_givenAuthAndIdempotencyKeyInBody_usesKey() throws Exception {
        Subscription sub = Subscription.builder()
                .userId(USER_ID)
                .plan(SubscriptionPlan.STARTER)
                .status(SubscriptionStatus.ACTIVE)
                .startDate(LocalDateTime.now())
                .build();
        subscriptionRepository.save(sub);

        performWithAuth(mockMvc, post("/api/subscriptions/record-message")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("idempotencyKey", "key-123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messageCount").exists());
    }

    // ---------- getUsage sin auth ----------
    @Test
    void getUsage_givenNoAuth_returns403() throws Exception {
        mockMvc.perform(get("/api/subscriptions/usage"))
                .andExpect(status().isForbidden());
    }

    // ---------- Internal: onPaymentFailed ----------
    @Test
    void internalOnPaymentFailed_givenValidKeyAndBody_returns200() throws Exception {
        String key = internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key";
        mockMvc.perform(post("/api/internal/on-payment-failed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(objectMapper.writeValueAsString(Map.of("userId", USER_ID, "externalPaymentId", "fail-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void internalOnPaymentFailed_givenInvalidKey_returns401() throws Exception {
        mockMvc.perform(post("/api/internal/on-payment-failed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", "wrong-key")
                        .content(objectMapper.writeValueAsString(Map.of("userId", USER_ID))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid X-Internal-Key"));
    }

    @Test
    void internalOnPaymentFailed_givenMissingUserId_returns400() throws Exception {
        String key = internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key";
        mockMvc.perform(post("/api/internal/on-payment-failed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(objectMapper.writeValueAsString(Map.of())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("userId required"));
    }

    // ---------- Internal: create-initial invalid key ----------
    @Test
    void internalCreateInitial_givenInvalidKey_returns401() throws Exception {
        mockMvc.perform(post("/api/internal/create-initial")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", "wrong-key")
                        .content(objectMapper.writeValueAsString(Map.of("userId", USER_ID))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Missing or invalid X-Internal-Key"));
    }

    // ---------- Internal: on-payment-approved missing body ----------
    @Test
    void internalOnPaymentApproved_givenMissingUserId_returns400() throws Exception {
        String key = internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key";
        mockMvc.perform(post("/api/internal/on-payment-approved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(objectMapper.writeValueAsString(Map.of("plan", "STARTER"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("userId and plan required"));
    }

    @Test
    void internalOnPaymentApproved_givenMissingPlan_returns400() throws Exception {
        String key = internalKey != null && !internalKey.isBlank() ? internalKey : "test-internal-key";
        mockMvc.perform(post("/api/internal/on-payment-approved")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Internal-Key", key)
                        .content(objectMapper.writeValueAsString(Map.of("userId", USER_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("userId and plan required"));
    }
}
