package com.tomirapaccioni.botplatform.webhook.service;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("InternalWebhookDispatchRequestParser")
class InternalWebhookDispatchRequestParserTest {

    private final InternalWebhookDispatchRequestParser parser = new InternalWebhookDispatchRequestParser();

    @Test
    @DisplayName("parse - userId Number + payload Map -> parse OK")
    void parse_userIdNumber_payloadMap_ok() {
        // Given
        Map<String, Object> body = Map.of(
                "userId", 10,
                "eventType", "bot_published",
                "payload", Map.of("k", "v")
        );

        // When
        InternalWebhookDispatchRequest req = parser.parse(body);

        // Then
        assertThat(req.userId()).isEqualTo(10L);
        assertThat(req.eventType()).isEqualTo(WebhookEventType.bot_published);
        assertThat(req.payload()).containsEntry("k", "v");
    }

    @Test
    @DisplayName("parse - userId String + payload null -> payload vacío")
    void parse_userIdString_payloadNull_payloadEmpty() {
        // Given
        Map<String, Object> body = Map.of(
                "userId", "20",
                "eventType", "payment_failed"
        );

        // When
        InternalWebhookDispatchRequest req = parser.parse(body);

        // Then
        assertThat(req.userId()).isEqualTo(20L);
        assertThat(req.eventType()).isEqualTo(WebhookEventType.payment_failed);
        assertThat(req.payload()).isEmpty();
    }
}

