package com.tomirapaccioni.botplatform.webhook.mapper;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.dto.WebhookEndpointResponseDTO;
import org.springframework.stereotype.Component;

@Component
public class WebhookEndpointMapper {

    public WebhookEndpointResponseDTO toResponse(WebhookEndpoint endpoint, boolean includeSecret) {
        if (endpoint == null) return null;
        return WebhookEndpointResponseDTO.builder()
                .id(endpoint.getId())
                .url(endpoint.getUrl())
                .secret(includeSecret ? endpoint.getSecret() : (endpoint.getSecret() != null ? "***" : null))
                .events(endpoint.getEvents())
                .active(endpoint.getActive())
                .createdAt(endpoint.getCreatedAt())
                .build();
    }
}

