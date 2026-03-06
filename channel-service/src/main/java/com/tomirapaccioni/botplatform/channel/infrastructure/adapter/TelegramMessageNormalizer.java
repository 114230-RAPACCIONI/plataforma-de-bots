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
 * Normaliza payloads de webhook Telegram al DTO universal BotMessageRequest.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramMessageNormalizer {

    private static final String CHANNEL = "telegram";

    private final ObjectMapper objectMapper;

    /**
     * Convierte el payload JSON de Telegram a BotMessageRequest.
     *
     * @param payload   JSON crudo del webhook
     * @param connection Conexión (botId, userId)
     * @return BotMessageRequest o null si el payload no es un mensaje de texto válido
     */
    public BotMessageRequest normalize(String payload, ChannelConnection connection) {
        if (payload == null || connection == null) return null;
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode message = root.path("message");
            if (message.isMissingNode()) return null;

            JsonNode from = message.path("from");
            JsonNode chat = message.path("chat");
            JsonNode textNode = message.path("text");
            if (textNode.isMissingNode() || textNode.isNull()) return null;
            String text = textNode.asText();
            if (text.isBlank()) return null;

            long chatId = chat.path("id").asLong();
            long fromId = from.path("id").asLong();
            String firstName = from.path("first_name").asText("");
            String lastName = from.path("last_name").asText("");
            String userName = (firstName + " " + lastName).trim();
            if (userName.isBlank()) userName = from.path("username").asText("");

            long date = message.path("date").asLong(0);

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("channel", CHANNEL);
            metadata.put("externalContactId", String.valueOf(fromId));

            return BotMessageRequest.builder()
                    .botId(connection.getBotId())
                    .userId(String.valueOf(connection.getUserId()))
                    .message(text)
                    .sessionId(String.valueOf(chatId))
                    .requestId("tg:" + message.path("message_id").asText(""))
                    .metadata(metadata)
                    .build();
        } catch (Exception e) {
            log.warn("Error normalizando payload Telegram: {}", e.getMessage());
            return null;
        }
    }
}
