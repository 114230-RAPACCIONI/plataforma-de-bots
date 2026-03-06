package com.tomirapaccioni.botplatform.channel.infrastructure.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("InstagramMessageNormalizer")
class InstagramMessageNormalizerTest {

    private InstagramMessageNormalizer normalizer;
    private ChannelConnection connection;

    @BeforeEach
    void setUp() {
        normalizer = new InstagramMessageNormalizer(new ObjectMapper());
        connection = ChannelConnection.builder()
                .id(1L)
                .botId("my-bot")
                .userId(100L)
                .channelType("instagram")
                .credentials("{\"pageAccessToken\":\"x\"}")
                .status("CONNECTED")
                .build();
    }

    @Test
    @DisplayName("GIVEN payload Instagram con texto WHEN normalize THEN BotMessageRequest correcto")
    void givenInstagramPayload_whenNormalize_thenReturnsCorrectRequest() {
        String payload = """
                {
                  "object": "instagram",
                  "entry": [{
                    "messaging": [{
                      "sender": { "id": "123456789" },
                      "recipient": { "id": "987654321" },
                      "timestamp": 1709654400000,
                      "message": {
                        "mid": "mid.xxx",
                        "text": "Hola"
                      }
                    }]
                  }]
                }
                """;

        BotMessageRequest result = normalizer.normalize(payload, connection);

        assertThat(result).isNotNull();
        assertThat(result.getBotId()).isEqualTo("my-bot");
        assertThat(result.getUserId()).isEqualTo("100");
        assertThat(result.getMessage()).isEqualTo("Hola");
        assertThat(result.getSessionId()).isEqualTo("123456789");
        assertThat(result.getMetadata()).containsEntry("channel", "instagram");
        assertThat(result.getMetadata()).containsEntry("externalContactId", "123456789");
    }

    @Test
    @DisplayName("GIVEN payload object no instagram WHEN normalize THEN null")
    void givenPayloadWrongObject_whenNormalize_thenReturnsNull() {
        String payload = "{\"object\":\"whatsapp_business_account\",\"entry\":[]}";

        BotMessageRequest result = normalizer.normalize(payload, connection);

        assertThat(result).isNull();
    }
}
