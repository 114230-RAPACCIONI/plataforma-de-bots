package com.tomirapaccioni.botplatform.apikey.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateApiKeyRequestDTO {
    @NotBlank(message = "El nombre es requerido")
    private String name;
    private String botId;
    private Long organizationId;
}
