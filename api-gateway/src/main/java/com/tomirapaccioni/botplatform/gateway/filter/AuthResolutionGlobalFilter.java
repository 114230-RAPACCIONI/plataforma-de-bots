package com.tomirapaccioni.botplatform.gateway.filter;

import com.tomirapaccioni.botplatform.gateway.client.ApiKeyValidationClient;
import com.tomirapaccioni.botplatform.gateway.dto.ApiKeyValidationResult;
import com.tomirapaccioni.botplatform.gateway.util.GatewayResponseUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Añade X-Internal-Key a todas las peticiones hacia microservicios.
 * Si viene X-API-Key, valida contra api-key-service y añade X-User-Id y X-Bot-Id.
 */
@Slf4j
@Component
public class AuthResolutionGlobalFilter implements GlobalFilter, Ordered {

    private final ApiKeyValidationClient apiKeyValidationClient;
    private final String internalKey;
    private final String apiKeyServiceUrl;
    private final String corsAllowedOrigins;

    public AuthResolutionGlobalFilter(ApiKeyValidationClient apiKeyValidationClient,
                                      @Value("${app.internal-key:}") String internalKey,
                                      @Value("${app.api-key-service-url:http://localhost:8085}") String apiKeyServiceUrl,
                                      @Value("${CORS_ALLOWED_ORIGINS:http://localhost:4200,http://localhost:3000,http://localhost:5173,http://127.0.0.1:4200}") String corsAllowedOrigins) {
        this.apiKeyValidationClient = apiKeyValidationClient;
        this.internalKey = internalKey != null ? internalKey : "";
        this.apiKeyServiceUrl = apiKeyServiceUrl != null ? apiKeyServiceUrl.trim().replaceAll("/$", "") : "";
        this.corsAllowedOrigins = corsAllowedOrigins != null ? corsAllowedOrigins : "";
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");

        if (StringUtils.hasText(apiKey)) {
            return validateApiKeyAndContinue(apiKey, exchange, chain);
        }

        return chain.filter(mutateRequestWithInternalKey(exchange));
    }

    private Mono<Void> validateApiKeyAndContinue(String apiKey, ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!StringUtils.hasText(apiKeyServiceUrl)) {
            log.warn("X-API-Key present but api-key-service URL not configured");
            return chain.filter(mutateRequestWithInternalKey(exchange));
        }

        return apiKeyValidationClient.validate(apiKey)
                .flatMap(result -> chain.filter(mutateRequestWithAuthHeaders(exchange, result)))
                .onErrorResume(e -> {
                    log.debug("API Key validation failed: {}", e.getMessage());
                    return GatewayResponseUtils.writeJsonErrorWithCors(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Invalid or expired API Key", corsAllowedOrigins);
                });
    }

    private ServerWebExchange mutateRequestWithInternalKey(ServerWebExchange exchange) {
        if (!StringUtils.hasText(internalKey)) {
            return exchange;
        }
        return exchange.mutate()
                .request(r -> r.headers(h -> h.set("X-Internal-Key", internalKey)))
                .build();
    }

    private ServerWebExchange mutateRequestWithAuthHeaders(ServerWebExchange exchange, ApiKeyValidationResult result) {
        return exchange.mutate()
                .request(r -> {
                    r.headers(h -> {
                        if (StringUtils.hasText(internalKey)) {
                            h.set("X-Internal-Key", internalKey);
                        }
                        if (result.hasUserId()) {
                            h.set("X-User-Id", String.valueOf(result.getUserId()));
                        }
                        if (result.hasBotId()) {
                            h.set("X-Bot-Id", result.getBotId());
                        }
                    });
                })
                .build();
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
