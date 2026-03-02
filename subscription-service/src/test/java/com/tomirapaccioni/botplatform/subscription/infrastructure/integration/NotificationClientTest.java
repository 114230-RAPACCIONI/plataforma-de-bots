package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import com.tomirapaccioni.botplatform.subscription.SubscriptionServiceApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = SubscriptionServiceApplication.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "app.notification.url=http://localhost:9090")
class NotificationClientTest {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private NotificationClient client;

    @Value("${app.notification.url:http://localhost:9090}")
    private String configuredNotificationUrl;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(client, "notificationUrl", configuredNotificationUrl);
    }

    @Nested
    @DisplayName("sendSubscriptionActivated")
    class SendSubscriptionActivated {

        @Test
        void givenUrlConfiguredAndServerOk_whenSend_thenReturnsTrue() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/notifications/subscription-activated")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            boolean result = client.sendSubscriptionActivated("a@b.com", "User", "STARTER");

            assertThat(result).isTrue();
            server.verify();
        }

        @Test
        void givenNullName_whenSend_thenSendsEmptyName() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/notifications/subscription-activated")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            boolean result = client.sendSubscriptionActivated("a@b.com", null, "FREE");

            assertThat(result).isTrue();
            server.verify();
        }
    }

    @Nested
    @DisplayName("sendPaymentFailed")
    class SendPaymentFailed {

        @Test
        void givenUrlConfiguredAndServerOk_whenSend_thenReturnsTrue() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/notifications/payment-failed")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            boolean result = client.sendPaymentFailed("a@b.com", "User", "STARTER");

            assertThat(result).isTrue();
            server.verify();
        }
    }

    @Nested
    @DisplayName("sendMessageLimit")
    class SendMessageLimit {

        @Test
        void givenUrlConfiguredAndServerOk_whenSend_thenReturnsTrue() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/notifications/message-limit")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            boolean result = client.sendMessageLimit("a@b.com", "User", 900, 1000, 90.0);

            assertThat(result).isTrue();
            server.verify();
        }
    }

    @Nested
    @DisplayName("url no configurada")
    class UrlNotConfigured {

        @Test
        void givenEmptyUrl_whenSendSubscriptionActivated_thenReturnsFalse() {
            ReflectionTestUtils.setField(client, "notificationUrl", "");

            boolean result = client.sendSubscriptionActivated("a@b.com", "User", "STARTER");

            assertThat(result).isFalse();
        }
    }
}
