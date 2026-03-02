package com.tomirapaccioni.botplatform.subscription.infrastructure.integration;

import com.tomirapaccioni.botplatform.subscription.SubscriptionServiceApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = SubscriptionServiceApplication.class)
@TestPropertySource(properties = "app.bot-catalog.url=http://localhost")
@ActiveProfiles("test")
class BotCatalogClientTest {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private BotCatalogClient client;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @Test
    void getBotsByUserId_givenUrlConfiguredAndServerReturnsList_whenCall_thenReturnsList() {
        // Given
        Long userId = 1L;
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/bots/by-user/1")))
                .andRespond(withSuccess("[{\"id\":\"bot-1\",\"name\":\"Bot1\"}]", MediaType.APPLICATION_JSON));

        // When
        List<Map<String, Object>> result = client.getBotsByUserId(userId);

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).get("id")).isEqualTo("bot-1");
        assertThat(result.get(0).get("name")).isEqualTo("Bot1");
        server.verify();
    }

    @Test
    void getBotsByUserId_givenNullUserId_returnsEmptyList() {
        // When
        List<Map<String, Object>> result = client.getBotsByUserId(null);

        // Then
        assertThat(result).isEmpty();
        server.verify();
    }

    @Test
    void getBotCountByUserId_givenServerReturnsTwoBots_returns2() {
        // Given
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/bots/by-user/2")))
                .andRespond(withSuccess("[{\"id\":\"a\"},{\"id\":\"b\"}]", MediaType.APPLICATION_JSON));

        // When
        int result = client.getBotCountByUserId(2L);

        // Then
        assertThat(result).isEqualTo(2);
        server.verify();
    }
}
