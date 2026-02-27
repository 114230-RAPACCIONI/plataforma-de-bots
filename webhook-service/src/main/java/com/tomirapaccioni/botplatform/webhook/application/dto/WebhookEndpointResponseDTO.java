package com.tomirapaccioni.botplatform.webhook.application.dto;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class WebhookEndpointResponseDTO {

    private Long id;
    private String url;
    private String secret;       // solo en create; en list puede ser null o enmascarado
    private List<WebhookEventType> events;
    private Boolean active;
    private LocalDateTime createdAt;

    public static WebhookEndpointResponseDTO from(WebhookEndpoint e, boolean includeSecret) {
        return WebhookEndpointResponseDTO.builder()
                .id(e.getId())
                .url(e.getUrl())
                .secret(includeSecret ? e.getSecret() : (e.getSecret() != null ? "***" : null))
                .events(e.getEvents())
                .active(e.getActive())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
