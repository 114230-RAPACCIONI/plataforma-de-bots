package com.tomirapaccioni.botplatform.gateway.client;

import com.tomirapaccioni.botplatform.gateway.dto.ApiKeyValidationResult;
import reactor.core.publisher.Mono;

/**
 * Cliente para validar API Keys contra el api-key-service.
 */
public interface ApiKeyValidationClient {

    /**
     * Valida la API Key y devuelve userId y botId si es válida.
     *
     * @param apiKey API Key a validar
     * @return Mono con el resultado, o error si la clave es inválida o el servicio falla
     */
    Mono<ApiKeyValidationResult> validate(String apiKey);
}
