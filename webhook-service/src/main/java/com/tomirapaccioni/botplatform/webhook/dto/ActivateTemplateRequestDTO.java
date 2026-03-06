package com.tomirapaccioni.botplatform.webhook.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ActivateTemplateRequestDTO {

    /** URL del webhook (obligatorio para Zapier, Slack, etc.). */
    @NotBlank(message = "url es obligatorio")
    @Size(max = 2048)
    private String url;

    @Size(max = 255)
    private String name;

    /** Eventos a suscribir (opcional; si no se envía, se usan los default de la plantilla). */
    private List<String> events;
}
