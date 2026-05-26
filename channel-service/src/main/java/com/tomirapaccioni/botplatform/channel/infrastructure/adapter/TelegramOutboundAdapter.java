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
 * Envía mensajes al usuario vía API de Telegram.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramOutboundAdapter {

    private static final String TELEGRAM_API = "https://api.telegram.org/bot";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Envía un mensaje de texto a un chat de Telegram.
     *
     * @param credentials JSON con botToken (ej. {"botToken":"123:ABC"})
     * @param chatId      ID del chat (puede ser numérico o string)
     * @param text        Texto a enviar
     * @return true si se envió correctamente
     */
    public boolean sendMessage(String credentials, String chatId, String text) {
        if (credentials == null || chatId == null || text == null) return false;
        try {
            JsonNode node = objectMapper.readTree(credentials);
            String token = node.path("botToken").asText(null);
            if (token == null || token.isBlank()) return false;

            String url = TELEGRAM_API + token + "/sendMessage";
            Map<String, Object> body = Map.of(
                    "chat_id", chatId,
                    "text", text
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<>(body, headers), String.class);
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("Error enviando mensaje a Telegram: {}", e.getMessage());
            return false;
        }
    }
}
