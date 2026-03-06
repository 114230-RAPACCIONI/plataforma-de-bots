package com.tomirapaccioni.botplatform.webhook.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateIntegrationRequestDTO {

    @Size(max = 255)
    private String name;

    @Size(max = 4096)
    private String config;

    private Boolean active;
}
