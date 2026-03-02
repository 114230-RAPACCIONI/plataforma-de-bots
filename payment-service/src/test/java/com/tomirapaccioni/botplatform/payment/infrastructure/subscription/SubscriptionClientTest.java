package com.tomirapaccioni.botplatform.payment.infrastructure.subscription;

import com.tomirapaccioni.botplatform.payment.PaymentServiceApplication;
import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = PaymentServiceApplication.class)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.subscription.url=http://localhost:8084",
        "app.payment.subscription-retry-max=1",
        "app.payment.subscription-retry-delay-ms=10"
})
class SubscriptionClientTest {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private SubscriptionClient client;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "http://localhost:8084");
    }

    @Test
    void onPaymentApproved_urlConfiguredAndServerOk_returnsTrue() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/on-payment-approved")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"status\":\"ok\"}", MediaType.APPLICATION_JSON));

        boolean result = client.onPaymentApproved(1L, SubscriptionPlan.STARTER, "mp-123");

        assertThat(result).isTrue();
        server.verify();
    }

    @Test
    void onPaymentFailed_urlConfiguredAndServerOk_returnsTrue() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/on-payment-failed")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        boolean result = client.onPaymentFailed(2L, "mp-456");

        assertThat(result).isTrue();
        server.verify();
    }

    @Test
    void onPaymentApproved_emptyUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");

        boolean result = client.onPaymentApproved(1L, SubscriptionPlan.STARTER, "mp-1");

        assertThat(result).isFalse();
    }

    @Test
    void onPaymentFailed_emptyUrl_returnsFalse() {
        ReflectionTestUtils.setField(client, "subscriptionUrl", "");

        boolean result = client.onPaymentFailed(1L, "mp-1");

        assertThat(result).isFalse();
    }
}
