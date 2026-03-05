package com.tomirapaccioni.botplatform.webhook.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class IntegrationConfigRequestDTO {

    @NotBlank(message = "type es obligatorio (ej. ZAPIER)")
    @Size(max = 32)
    private String type;

    @Size(max = 255)
    private String name;

    /** JSON con url, events[], secret (opcional). Para Zapier: {"url":"https://hooks.zapier.com/...", "events":["message_processed"], "secret":null} */
    @NotBlank(message = "config (JSON) es obligatorio")
    @Size(max = 4096)
    private String config;
}
