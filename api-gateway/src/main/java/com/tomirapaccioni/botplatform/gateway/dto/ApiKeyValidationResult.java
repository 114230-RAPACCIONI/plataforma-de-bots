package com.tomirapaccioni.botplatform.gateway.dto;

import lombok.Builder;
import lombok.Value;

/**
 * Resultado de la validación de una API Key contra el api-key-service.
 */
@Value
@Builder
public class ApiKeyValidationResult {

    Long userId;
    String botId;

    public boolean hasUserId() {
        return userId != null;
    }

    public boolean hasBotId() {
        return botId != null && !botId.isBlank();
    }
}
