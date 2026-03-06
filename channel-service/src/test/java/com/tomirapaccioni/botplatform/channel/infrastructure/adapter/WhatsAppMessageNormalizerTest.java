package com.tomirapaccioni.botplatform.channel.infrastructure.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WhatsAppMessageNormalizer")
class WhatsAppMessageNormalizerTest {

    private WhatsAppMessageNormalizer normalizer;
    private ChannelConnection connection;

    @BeforeEach
    void setUp() {
        normalizer = new WhatsAppMessageNormalizer(new ObjectMapper());
        connection = ChannelConnection.builder()
                .id(1L)
                .botId("my-bot")
                .userId(100L)
                .channelType("whatsapp")
                .credentials("{\"accessToken\":\"x\",\"phoneNumberId\":\"y\"}")
                .status("CONNECTED")
                .build();
    }

    @Test
    @DisplayName("GIVEN payload WhatsApp con texto WHEN normalize THEN BotMessageRequest correcto")
    void givenWhatsAppPayload_whenNormalize_thenReturnsCorrectRequest() {
        String payload = """
                {
                  "entry": [{
                    "changes": [{
                      "value": {
                        "messages": [{
                          "from": "5491112345678",
                          "id": "wamid.xxx",
                          "timestamp": "1709654400",
                          "text": { "body": "Hola" },
                          "type": "text"
                        }],
                        "contacts": [{ "profile": { "name": "Cliente" }, "wa_id": "5491112345678" }]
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
        assertThat(result.getSessionId()).isEqualTo("5491112345678");
        assertThat(result.getMetadata()).containsEntry("channel", "whatsapp");
        assertThat(result.getMetadata()).containsEntry("externalContactId", "5491112345678");
    }

    @Test
    @DisplayName("GIVEN payload sin messages WHEN normalize THEN null")
    void givenPayloadWithoutMessages_whenNormalize_thenReturnsNull() {
        String payload = "{\"entry\":[{\"changes\":[{\"value\":{}}]}]}";

        BotMessageRequest result = normalizer.normalize(payload, connection);

        assertThat(result).isNull();
    }
}
