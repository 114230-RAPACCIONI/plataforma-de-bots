package com.tomirapaccioni.botplatform.runtime.application.dto;

import jakarta.validation.constraints.NotBlank;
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
    private String botId;

    @NotBlank(message = "El userId es obligatorio")
    private String userId;

    @NotBlank(message = "El mensaje no puede estar vacío")
    private String message;

    private String sessionId;
    private Map<String, Object> metadata;
}
