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
 * Normaliza payloads de webhook Instagram Messaging (Meta) al DTO universal.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InstagramMessageNormalizer {

    private static final String CHANNEL = "instagram";

    private final ObjectMapper objectMapper;

    public BotMessageRequest normalize(String payload, ChannelConnection connection) {
        if (payload == null || connection == null) return null;
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (!"instagram".equals(root.path("object").asText(""))) return null;

            JsonNode entry = root.path("entry");
            if (entry.isMissingNode() || !entry.isArray() || entry.isEmpty()) return null;

            JsonNode messaging = entry.get(0).path("messaging");
            if (messaging.isMissingNode() || !messaging.isArray() || messaging.isEmpty()) return null;

            JsonNode event = messaging.get(0);
            JsonNode message = event.path("message");
            if (message.isMissingNode()) return null;

            JsonNode textNode = message.path("text");
            if (textNode.isMissingNode() || textNode.isNull()) return null;
            String text = textNode.asText();
            if (text.isBlank()) return null;

            String senderId = event.path("sender").path("id").asText("");
            String mid = message.path("mid").asText("");

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("channel", CHANNEL);
            metadata.put("externalContactId", senderId);

            return BotMessageRequest.builder()
                    .botId(connection.getBotId())
                    .userId(String.valueOf(connection.getUserId()))
                    .message(text)
                    .sessionId(senderId)
                    .requestId("ig:" + mid)
                    .metadata(metadata)
                    .build();
        } catch (Exception e) {
            log.warn("Error normalizando payload Instagram: {}", e.getMessage());
            return null;
        }
    }
}
