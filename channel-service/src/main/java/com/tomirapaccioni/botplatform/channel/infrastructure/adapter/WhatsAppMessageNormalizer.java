package com.tomirapaccioni.botplatform.channel.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * Normaliza payloads de webhook WhatsApp Cloud API (Meta) al DTO universal.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WhatsAppMessageNormalizer {

    private static final String CHANNEL = "whatsapp";

    private final ObjectMapper objectMapper;

    public BotMessageRequest normalize(String payload, ChannelConnection connection) {
        if (payload == null || connection == null) return null;
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode entry = root.path("entry");
            if (entry.isMissingNode() || !entry.isArray() || entry.isEmpty()) return null;

            JsonNode changes = entry.get(0).path("changes");
            if (changes.isMissingNode() || !changes.isArray() || changes.isEmpty()) return null;

            JsonNode value = changes.get(0).path("value");
            JsonNode messages = value.path("messages");
            if (messages.isMissingNode() || !messages.isArray() || messages.isEmpty()) return null;

            JsonNode msg = messages.get(0);
            if (!"text".equals(msg.path("type").asText(""))) return null;

            JsonNode textNode = msg.path("text");
            if (textNode.isMissingNode()) return null;
            String text = textNode.path("body").asText("");
            if (text.isBlank()) return null;

            String from = msg.path("from").asText("");
            String msgId = msg.path("id").asText("");
            String userName = extractUserName(value.path("contacts"), from);

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("channel", CHANNEL);
            metadata.put("externalContactId", from);

            return BotMessageRequest.builder()
                    .botId(connection.getBotId())
                    .userId(String.valueOf(connection.getUserId()))
                    .message(text)
                    .sessionId(from)
                    .requestId("wa:" + msgId)
                    .metadata(metadata)
                    .build();
        } catch (Exception e) {
            log.warn("Error normalizando payload WhatsApp: {}", e.getMessage());
            return null;
        }
    }

    private String extractUserName(JsonNode contacts, String waId) {
        if (contacts.isArray()) {
            for (JsonNode c : contacts) {
                if (waId.equals(c.path("wa_id").asText(""))) {
                    return c.path("profile").path("name").asText("");
                }
            }
        }
        return "";
    }
}
