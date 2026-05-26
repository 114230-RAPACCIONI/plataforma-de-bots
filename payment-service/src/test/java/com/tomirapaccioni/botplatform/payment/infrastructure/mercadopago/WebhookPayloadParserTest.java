package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("WebhookPayloadParser")
class WebhookPayloadParserTest {

    @Test
    @DisplayName("Given payload with data.id, When extractDataId, Then returns id")
    void extractDataId_withDataId_returnsId() {
        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("id", "12345"));

        String result = WebhookPayloadParser.extractDataId(payload);

        assertThat(result).isEqualTo("12345");
    }

    @Test
    @DisplayName("Given payload without data, When extractDataId, Then returns null")
    void extractDataId_withoutData_returnsNull() {
        Map<String, Object> payload = Map.of("type", "payment");

        String result = WebhookPayloadParser.extractDataId(payload);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("Given payload with data but no id, When extractDataId, Then returns null")
    void extractDataId_dataWithoutId_returnsNull() {
        Map<String, Object> payload = Map.of("type", "payment", "data", Map.of("other", "value"));

        String result = WebhookPayloadParser.extractDataId(payload);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("Given payload with data.id as number, When extractDataId, Then returns string")
    void extractDataId_idAsNumber_returnsString() {
        Map<String, Object> payload = Map.of("data", Map.of("id", 12345));

        String result = WebhookPayloadParser.extractDataId(payload);

        assertThat(result).isEqualTo("12345");
    }

    @Test
    @DisplayName("Given payload with type, When extractType, Then returns type")
    void extractType_returnsType() {
        Map<String, Object> payload = Map.of("type", "subscription_preapproval");

        String result = WebhookPayloadParser.extractType(payload);

        assertThat(result).isEqualTo("subscription_preapproval");
    }

    @Test
    @DisplayName("Given payload without type, When extractType, Then returns null")
    void extractType_withoutType_returnsNull() {
        Map<String, Object> payload = Map.of("data", Map.of("id", "123"));

        String result = WebhookPayloadParser.extractType(payload);

        assertThat(result).isNull();
    }
}
