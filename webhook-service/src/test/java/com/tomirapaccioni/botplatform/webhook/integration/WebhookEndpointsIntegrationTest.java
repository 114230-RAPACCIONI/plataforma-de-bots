package com.tomirapaccioni.botplatform.webhook.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.domain.DeliveryStatus;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookDelivery;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookDeliveryRepository;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookEndpointRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.task.scheduling.enabled=false",
        "jwt.secret=testSecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong",
        "app.internal.key=internal",
        "spring.datasource.url=jdbc:h2:mem:webhookdbtest;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@DisplayName("Webhook endpoints - integración")
class WebhookEndpointsIntegrationTest {

    private static final String SECRET = "testSecretKeyForJWTTokenGenerationThatShouldBeAtLeast256BitsLong";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WebhookEndpointRepository endpointRepository;
    @Autowired
    private WebhookDeliveryRepository deliveryRepository;

    @BeforeEach
    void setUp() {
        deliveryRepository.deleteAll();
        endpointRepository.deleteAll();
    }

    @Test
    @DisplayName("Flujo: crear endpoint -> listar -> dispatch interno crea delivery")
    void flow_create_list_internalDispatch_createsDelivery() throws Exception {
        // Given
        String bearer = "Bearer " + createToken(10L);

        // When: crear webhook
        String createResponse = mockMvc.perform(post("/api/webhooks")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"https://example.com","events":["bot_published"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.secret").isString())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Map<?, ?> created = objectMapper.readValue(createResponse, Map.class);
        Long endpointId = ((Number) created.get("id")).longValue();

        // Then: listar devuelve el endpoint y oculta secret
        mockMvc.perform(get("/api/webhooks")
                        .header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(endpointId))
                .andExpect(jsonPath("$[0].secret").value("***"));

        // When: dispatch interno
        mockMvc.perform(post("/api/internal/webhooks/dispatch")
                        .header("X-Internal-Key", "internal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":10,"eventType":"bot_published","payload":{"k":"v"}}
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("accepted"));

        // Then: existe delivery PENDING asociado al endpoint
        List<WebhookDelivery> deliveries = deliveryRepository.findAll();
        assertThat(deliveries).hasSize(1);
        assertThat(deliveries.get(0).getEndpointId()).isEqualTo(endpointId);
        assertThat(deliveries.get(0).getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(deliveries.get(0).getPayload()).contains("\"event\":\"bot_published\"");
    }

    private String createToken(Long userId) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("user")
                .claim("userId", userId)
                .claim("type", "access")
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();
    }
}

