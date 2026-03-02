package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import com.tomirapaccioni.botplatform.subscription.SubscriptionServiceApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = SubscriptionServiceApplication.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "app.webhook.url=http://localhost:9091")
class WebhookClientTest {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private WebhookClient client;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
        ReflectionTestUtils.setField(client, "webhookUrl", "http://localhost:9091");
    }

    @Nested
    @DisplayName("isConfigured")
    class IsConfigured {

        @Test
        void givenUrlConfigured_whenIsConfigured_thenReturnsTrue() {
            assertThat(client.isConfigured()).isTrue();
        }

        @Test
        void givenUrlEmpty_whenIsConfigured_thenReturnsFalse() {
            ReflectionTestUtils.setField(client, "webhookUrl", "");

            assertThat(client.isConfigured()).isFalse();
        }

        @Test
        void givenUrlNull_whenIsConfigured_thenReturnsFalse() {
            ReflectionTestUtils.setField(client, "webhookUrl", null);

            assertThat(client.isConfigured()).isFalse();
        }

        @Test
        void givenUrlBlank_whenIsConfigured_thenReturnsFalse() {
            ReflectionTestUtils.setField(client, "webhookUrl", "   ");

            assertThat(client.isConfigured()).isFalse();
        }
    }

    @Nested
    @DisplayName("dispatch")
    class Dispatch {

        @Test
        void givenConfiguredAndValidParams_whenDispatch_thenSendsRequest() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/webhooks/dispatch")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            client.dispatch(1L, "subscription.created", Map.of("plan", "STARTER"));

            server.verify();
        }

        @Test
        void givenPayloadNull_whenDispatch_thenSendsEmptyPayload() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/webhooks/dispatch")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            client.dispatch(2L, "subscription.cancelled", null);

            server.verify();
        }

        @Test
        void givenUrlNotConfigured_whenDispatch_thenDoesNotSendRequest() {
            ReflectionTestUtils.setField(client, "webhookUrl", "");

            client.dispatch(1L, "test", Map.of());

            server.verify();
        }

        @Test
        void givenUserIdNull_whenDispatch_thenDoesNotSendRequest() {
            client.dispatch(null, "test", Map.of());

            server.verify();
        }

        @Test
        void givenEventTypeNull_whenDispatch_thenDoesNotSendRequest() {
            client.dispatch(1L, null, Map.of());

            server.verify();
        }
    }
}
