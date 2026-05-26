package com.tomirapaccioni.botplatform.channel.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * DTO para enviar a bot-runtime (compatible con BotRequestDTO).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotMessageRequest {

    @NotBlank
    @Size(max = 100)
    private String botId;

    @NotBlank
    @Size(max = 50)
    private String userId;

    @NotBlank
    @Size(max = 5000)
    private String message;

    @Size(max = 255)
    private String sessionId;

    @Size(max = 255)
    private String requestId;

    private Map<String, Object> metadata;
}
