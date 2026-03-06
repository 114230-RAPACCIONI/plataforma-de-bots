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
 * Envía mensajes al usuario vía WhatsApp Cloud API (Meta).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WhatsAppOutboundAdapter {

    private static final String META_GRAPH_API = "https://graph.facebook.com/v21.0/";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Envía un mensaje de texto por WhatsApp.
     * Credentials: {"accessToken":"...", "phoneNumberId":"..."}
     */
    public boolean sendMessage(String credentials, String toPhone, String text) {
        if (credentials == null || toPhone == null || text == null) return false;
        try {
            JsonNode node = objectMapper.readTree(credentials);
            String token = node.path("accessToken").asText(null);
            String phoneNumberId = node.path("phoneNumberId").asText(null);
            if (token == null || phoneNumberId == null) return false;

            String url = META_GRAPH_API + phoneNumberId + "/messages";
            Map<String, Object> body = Map.of(
                    "messaging_product", "whatsapp",
                    "to", toPhone.replaceAll("[^0-9]", ""),
                    "type", "text",
                    "text", Map.of("body", text)
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(token);
            ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<>(body, headers), String.class);
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("Error enviando mensaje a WhatsApp: {}", e.getMessage());
            return false;
        }
    }
}
