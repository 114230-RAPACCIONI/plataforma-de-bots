package com.tomirapaccioni.botplatform.gateway.client;

import reactor.core.publisher.Mono;

/**
 * Cliente para obtener límites de rate (rpm/rpd) por usuario desde subscription-service.
 */
public interface SubscriptionRateLimitClient {

    /**
     * Obtiene el límite de requests por minuto para el usuario (según su plan).
     * Usa caché con TTL corto. -1 o error → sin límite por plan (usar default del gateway).
     */
    Mono<Integer> getRateLimitRpm(Long userId);
}
