package com.tomirapaccioni.botplatform.channel.infrastructure.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TelegramMessageNormalizer")
class TelegramMessageNormalizerTest {

    private TelegramMessageNormalizer normalizer;
    private ChannelConnection connection;

    @BeforeEach
    void setUp() {
        normalizer = new TelegramMessageNormalizer(new ObjectMapper());
        connection = ChannelConnection.builder()
                .id(1L)
                .botId("my-bot")
                .userId(100L)
                .channelType("telegram")
                .credentials("{\"botToken\":\"123:ABC\"}")
                .status("CONNECTED")
                .build();
    }

    @Test
    @DisplayName("GIVEN payload Telegram con texto WHEN normalize THEN BotMessageRequest correcto")
    void givenTelegramTextPayload_whenNormalize_thenReturnsCorrectRequest() {
        String payload = """
                {
                  "message": {
                    "message_id": 123,
                    "from": {"id": 987654321, "first_name": "Juan", "last_name": "Pérez", "username": "juanp"},
                    "chat": {"id": 987654321, "type": "private"},
                    "date": 1709654400,
                    "text": "Hola, ¿cuál es el horario?"
                  }
                }
                """;

        BotMessageRequest result = normalizer.normalize(payload, connection);

        assertThat(result).isNotNull();
        assertThat(result.getBotId()).isEqualTo("my-bot");
        assertThat(result.getUserId()).isEqualTo("100");
        assertThat(result.getMessage()).isEqualTo("Hola, ¿cuál es el horario?");
        assertThat(result.getSessionId()).isEqualTo("987654321");
        assertThat(result.getMetadata()).containsEntry("channel", "telegram");
        assertThat(result.getMetadata()).containsEntry("externalContactId", "987654321");
    }

    @Test
    @DisplayName("GIVEN payload sin message WHEN normalize THEN null")
    void givenPayloadWithoutMessage_whenNormalize_thenReturnsNull() {
        String payload = "{\"update_id\": 123}";

        BotMessageRequest result = normalizer.normalize(payload, connection);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("GIVEN payload sin texto (ej. foto) WHEN normalize THEN null")
    void givenPayloadWithoutText_whenNormalize_thenReturnsNull() {
        String payload = """
                {
                  "message": {
                    "message_id": 124,
                    "from": {"id": 1, "first_name": "A"},
                    "chat": {"id": 1},
                    "photo": []
                  }
                }
                """;

        BotMessageRequest result = normalizer.normalize(payload, connection);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("GIVEN connection null WHEN normalize THEN null")
    void givenNullConnection_whenNormalize_thenReturnsNull() {
        String payload = "{\"message\":{\"from\":{\"id\":1},\"chat\":{\"id\":1},\"text\":\"Hi\"}}";

        BotMessageRequest result = normalizer.normalize(payload, null);

        assertThat(result).isNull();
    }
}
