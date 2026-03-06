package com.tomirapaccioni.botplatform.payment.infrastructure.identity;

import com.tomirapaccioni.botplatform.payment.PaymentServiceApplication;
import com.tomirapaccioni.botplatform.payment.application.dto.MeResponseDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = PaymentServiceApplication.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "app.identity.url=http://localhost:8081")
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

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(client, "identityUrl", "http://localhost:8081");
    }

    @Test
    void getMe_urlConfiguredAndServerOk_returnsMeResponse() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/auth/me")))
                .andExpect(header("Authorization", "Bearer token123"))
                .andRespond(withSuccess("{\"userId\":1,\"email\":\"user@test.com\",\"name\":\"User\"}", MediaType.APPLICATION_JSON));

        MeResponseDTO result = client.getMe("Bearer token123");

        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(1L);
        assertThat(result.getEmail()).isEqualTo("user@test.com");
        server.verify();
    }

    @Test
    void getMe_tokenWithoutBearerPrefix_addsBearer() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/auth/me")))
                .andExpect(header("Authorization", "Bearer token456"))
                .andRespond(withSuccess("{\"userId\":2,\"email\":\"a@b.com\"}", MediaType.APPLICATION_JSON));

        MeResponseDTO result = client.getMe("token456");

        assertThat(result).isNotNull();
        assertThat(result.getEmail()).isEqualTo("a@b.com");
        server.verify();
    }

    @Test
    void getMe_emptyUrl_returnsNull() {
        ReflectionTestUtils.setField(client, "identityUrl", "");

        MeResponseDTO result = client.getMe("Bearer token");

        assertThat(result).isNull();
        server.verify();
    }

    @Test
    void getMe_identityServiceError_returnsNull() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/api/auth/me")))
                .andRespond(withServerError());

        MeResponseDTO result = client.getMe("Bearer token");

        assertThat(result).isNull();
        server.verify();
    }
}
