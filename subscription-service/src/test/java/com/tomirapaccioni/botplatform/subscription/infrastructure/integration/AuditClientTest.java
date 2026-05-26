package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import com.tomirapaccioni.botplatform.subscription.SubscriptionServiceApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = {SubscriptionServiceApplication.class, AuditClientTest.SyncExecutorConfig.class})
@ActiveProfiles("test")
@TestPropertySource(properties = "app.audit.url=http://localhost:9092")
class AuditClientTest {

    @Configuration
    static class SyncExecutorConfig {
        @Bean
        @Primary
        public TaskExecutor taskExecutor() {
            return new SyncTaskExecutor();
        }
    }

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private AuditClient client;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
        ReflectionTestUtils.setField(client, "auditServiceUrl", "http://localhost:9092");
    }

    @Nested
    @DisplayName("record")
    class Record {

        @Test
        void givenUrlConfiguredAndAllParams_whenRecord_thenSendsRequest() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/audit/events")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            client.record(1L, "subscription.created", "subscription", "sub-123", "{\"plan\":\"STARTER\"}");

            server.verify();
        }

        @Test
        void givenUrlConfiguredAndMinimalParams_whenRecord_thenSendsRequest() {
            server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/audit/events")))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            client.record(2L, "subscription.cancelled", null, null, null);

            server.verify();
        }

        @Test
        void givenUrlEmpty_whenRecord_thenDoesNotSendRequest() {
            ReflectionTestUtils.setField(client, "auditServiceUrl", "");

            client.record(1L, "test", "type", "id", "meta");

            server.verify();
        }

        @Test
        void givenUrlNull_whenRecord_thenDoesNotSendRequest() {
            ReflectionTestUtils.setField(client, "auditServiceUrl", null);

            client.record(1L, "test", "type", "id", "meta");

            server.verify();
        }

        @Test
        void givenUrlBlank_whenRecord_thenDoesNotSendRequest() {
            ReflectionTestUtils.setField(client, "auditServiceUrl", "   ");

            client.record(1L, "test", "type", "id", "meta");

            server.verify();
        }
    }
}
