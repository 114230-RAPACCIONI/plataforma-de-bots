package com.tomirapaccioni.botplatform.channel.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Envía mensajes al usuario vía Instagram Messaging API (Meta).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InstagramOutboundAdapter {

    private static final String META_GRAPH_API = "https://graph.facebook.com/v21.0/me/messages";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Envía un mensaje de texto por Instagram.
     * Credentials: {"pageAccessToken":"..."}
     */
    public boolean sendMessage(String credentials, String recipientId, String text) {
        if (credentials == null || recipientId == null || text == null) return false;
        try {
            JsonNode node = objectMapper.readTree(credentials);
            String token = node.path("pageAccessToken").asText(null);
            if (token == null || token.isBlank()) return false;

            Map<String, Object> body = Map.of(
                    "recipient", Map.of("id", recipientId),
                    "message", Map.of("text", text)
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(token);
            ResponseEntity<String> resp = restTemplate.exchange(META_GRAPH_API, HttpMethod.POST,
                    new HttpEntity<>(body, headers), String.class);
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("Error enviando mensaje a Instagram: {}", e.getMessage());
            return false;
        }
    }
}
