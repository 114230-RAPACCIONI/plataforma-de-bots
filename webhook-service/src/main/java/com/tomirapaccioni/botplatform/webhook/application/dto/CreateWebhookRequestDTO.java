package com.tomirapaccioni.botplatform.webhook.application.dto;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class CreateWebhookRequestDTO {

    @NotBlank(message = "La URL es obligatoria")
    @Size(max = 2048)
    private String url;

    @Size(max = 512)
    private String secret;

    @NotEmpty(message = "Al menos un evento es requerido")
    private List<WebhookEventType> events;
}
