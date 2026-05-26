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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = SubscriptionServiceApplication.class)
@TestPropertySource(properties = "app.identity.url=http://localhost")
@ActiveProfiles("test")
class IdentityClientTest {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private IdentityClient client;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @Test
    void getUserById_givenServerReturnsUser_whenCall_thenReturnsUserInfo() {
        // Given
        Long userId = 1L;
        String json = "{\"id\":1,\"email\":\"u@test.com\",\"name\":\"Test User\"}";
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/users/1")))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        // When
        IdentityClient.UserInfo result = client.getUserById(userId);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.id).isEqualTo(1L);
        assertThat(result.email).isEqualTo("u@test.com");
        assertThat(result.name).isEqualTo("Test User");
        server.verify();
    }

    @Test
    void getUserById_givenServerReturns404_whenCall_thenReturnsNull() {
        // Given: no expectation -> real request would fail; with empty url the client returns null without calling
        // (app.identity.url is set so it will call - we need to expect a request and respond with 404)
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/internal/users/999")))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound());

        // When
        IdentityClient.UserInfo result = client.getUserById(999L);

        // Then
        assertThat(result).isNull();
        server.verify();
    }
}
