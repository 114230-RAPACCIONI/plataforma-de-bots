package com.tomirapaccioni.botplatform.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test E2E del flujo crítico: registro → login → crear bot → enviar mensaje vía gateway.
 *
 * <p>Requisitos:</p>
 * <ul>
 *   <li>Servicios en ejecución: {@code docker compose up -d} (o equivalente)</li>
 *   <li>Ejecutar con: {@code mvn verify -pl e2e-tests -De2e.enabled=true}</li>
 * </ul>
 *
 * <p>Si no se pasa {@code -De2e.enabled=true}, el test se omite.</p>
 */
@Tag("e2e")
@EnabledIfSystemProperty(named = "e2e.enabled", matches = "true")
@DisplayName("E2E - Flujo crítico: registro → login → bot → mensaje")
class CriticalFlowE2ETest {

    private static final String BASE_URL = System.getProperty("e2e.base.url", "http://localhost:8080");
    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 30_000;

    private final RestTemplate restTemplate = createRestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static RestTemplate createRestTemplate() {
        org.springframework.http.client.SimpleClientHttpRequestFactory factory =
                new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(READ_TIMEOUT_MS);
        return new RestTemplate(factory);
    }

    @BeforeEach
    void checkGatewayReachable() {
        try {
            ResponseEntity<String> health = restTemplate.getForEntity(BASE_URL + "/actuator/health", String.class);
            Assumptions.assumeTrue(health.getStatusCode().is2xxSuccessful(),
                    "Gateway no respondió OK en " + BASE_URL);
        } catch (Exception e) {
            Assumptions.assumeTrue(false,
                    "Gateway no alcanzable en " + BASE_URL + ". Ejecutar 'docker compose up -d' y esperar a que los servicios estén listos. Error: " + e.getMessage());
        }
    }

    @Test
    @DisplayName("Flujo completo: register → create bot → publish → create API key → send message")
    void fullFlow_registerCreateBotPublishApiKeySendMessage() throws Exception {
        String uniqueEmail = "e2e-" + System.currentTimeMillis() + "@e2e.test";

        // 1. Register
        RegisterResult registerResult = register(uniqueEmail);
        assertThat(registerResult.token()).isNotBlank();

        // 2. on-user-registered (crea suscripción inicial)
        callOnUserRegistered(registerResult.token(), uniqueEmail, registerResult.userId(), registerResult.verificationToken());

        // 3. Create bot
        String botId = createBot(registerResult.token());
        assertThat(botId).isNotBlank();

        // 4. Publish bot version
        publishBot(registerResult.token(), botId);

        // 5. Create API key
        String apiKey = createApiKey(registerResult.token(), botId);
        assertThat(apiKey).isNotBlank();

        // 6. Send message with X-API-Key
        ResponseEntity<String> messageResponse = sendMessage(apiKey, botId, String.valueOf(registerResult.userId()), "Hola desde E2E");
        assertThat(messageResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = objectMapper.readTree(messageResponse.getBody());
        assertThat(body.has("success")).isTrue();
        assertThat(body.has("message")).isTrue();
    }

    private record RegisterResult(String token, long userId, String verificationToken) {}

    private RegisterResult register(String email) throws Exception {
        Map<String, Object> body = Map.of(
                "email", email,
                "password", "password123",
                "name", "E2E User"
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> response = restTemplate.exchange(
                BASE_URL + "/api/auth/register",
                HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), headers),
                String.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode node = objectMapper.readTree(response.getBody());
        return new RegisterResult(
                node.get("token").asText(),
                node.get("userId").asLong(),
                node.has("verificationToken") ? node.get("verificationToken").asText() : ""
        );
    }

    private void callOnUserRegistered(String token, String email, Long userId, String verificationToken) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);
        Map<String, Object> body = Map.of(
                "userId", userId,
                "email", email,
                "name", "E2E User",
                "verificationToken", verificationToken
        );
        ResponseEntity<String> response = restTemplate.exchange(
                BASE_URL + "/api/internal/on-user-registered",
                HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), headers),
                String.class
        );
        assertThat(response.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
    }

    private String createBot(String token) throws Exception {
        Map<String, Object> body = Map.of(
                "id", "e2e-bot-" + System.currentTimeMillis(),
                "name", "E2E Test Bot",
                "type", "GENERAL",
                "description", "Bot para test E2E"
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);
        ResponseEntity<String> response = restTemplate.exchange(
                BASE_URL + "/api/user/bots",
                HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), headers),
                String.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return objectMapper.readTree(response.getBody()).get("id").asText();
    }

    private void publishBot(String token, String botId) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        ResponseEntity<String> response = restTemplate.exchange(
                BASE_URL + "/api/user/bots/" + botId + "/versions/publish",
                HttpMethod.POST,
                new HttpEntity<>(headers),
                String.class
        );
        assertThat(response.getStatusCode()).isIn(HttpStatus.OK, HttpStatus.CREATED);
    }

    private String createApiKey(String token, String botId) throws Exception {
        Map<String, Object> body = Map.of(
                "name", "E2E API Key",
                "botId", botId
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);
        ResponseEntity<String> response = restTemplate.exchange(
                BASE_URL + "/api/user/api-keys",
                HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), headers),
                String.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode node = objectMapper.readTree(response.getBody());
        return node.has("apiKey") ? node.get("apiKey").asText() : node.get("key").asText();
    }

    private ResponseEntity<String> sendMessage(String apiKey, String botId, String userId, String message) throws Exception {
        Map<String, Object> body = Map.of(
                "botId", botId,
                "userId", userId,
                "message", message,
                "sessionId", "e2e-session-" + System.currentTimeMillis()
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-API-Key", apiKey);
        return restTemplate.exchange(
                BASE_URL + "/api/bot/message",
                HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), headers),
                String.class
        );
    }
}
