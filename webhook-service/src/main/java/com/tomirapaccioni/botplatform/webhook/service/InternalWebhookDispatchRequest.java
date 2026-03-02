package com.tomirapaccioni.botplatform.webhook.service;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;

import java.util.Map;

public record InternalWebhookDispatchRequest(
        Long userId,
        WebhookEventType eventType,
        Map<String, Object> payload
) {}

