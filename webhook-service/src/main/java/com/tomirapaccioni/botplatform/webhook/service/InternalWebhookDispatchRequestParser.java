package com.tomirapaccioni.botplatform.webhook.service;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class InternalWebhookDispatchRequestParser {

    public InternalWebhookDispatchRequest parse(Map<String, Object> body) {
        Object userIdObj = body.get("userId");
        Object eventObj = body.get("eventType");
        Object payloadObj = body.get("payload");

        Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : Long.parseLong(userIdObj.toString());
        WebhookEventType eventType = WebhookEventType.valueOf(eventObj.toString());

        @SuppressWarnings("unchecked")
        Map<String, Object> payload = payloadObj instanceof Map ? (Map<String, Object>) payloadObj : Map.of();

        return new InternalWebhookDispatchRequest(userId, eventType, payload);
    }
}

