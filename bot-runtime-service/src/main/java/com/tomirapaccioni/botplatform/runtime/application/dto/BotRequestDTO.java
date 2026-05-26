package com.tomirapaccioni.botplatform.runtime.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotRequestDTO {

    @NotBlank(message = "El botId es obligatorio")
    @Size(max = 100)
    private String botId;

    @NotBlank(message = "El userId es obligatorio")
    @Size(max = 50)
    private String userId;

    @NotBlank(message = "El mensaje no puede estar vacío")
    @Size(max = 5000, message = "El mensaje no puede superar 5000 caracteres")
    private String message;

    @Size(max = 255)
    private String sessionId;

    /** Clave de idempotencia opcional: si el cliente reintenta, enviar el mismo valor para evitar doble conteo de uso. */
    @Size(max = 255)
    private String requestId;

    private Map<String, Object> metadata;
}
