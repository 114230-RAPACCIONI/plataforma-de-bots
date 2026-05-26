package com.tomirapaccioni.botplatform.gateway.client;

import com.tomirapaccioni.botplatform.gateway.dto.ApiKeyValidationResult;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Map;

/**
 * Implementación del cliente de validación de API Key usando WebClient.
 */
@Component
public class ApiKeyValidationClientImpl implements ApiKeyValidationClient {

    private static final String VALIDATE_PATH = "/api/internal/validate";

    private final WebClient webClient;
    private final String internalKey;
    private final String apiKeyServiceUrl;

    public ApiKeyValidationClientImpl(WebClient webClient,
                                      @Value("${app.internal-key:}") String internalKey,
                                      @Value("${app.api-key-service-url:http://localhost:8085}") String apiKeyServiceUrl) {
        this.webClient = webClient;
        this.internalKey = internalKey != null ? internalKey : "";
        this.apiKeyServiceUrl = apiKeyServiceUrl != null ? apiKeyServiceUrl.trim().replaceAll("/$", "") : "";
    }

    @Override
    public Mono<ApiKeyValidationResult> validate(String apiKey) {
        if (!StringUtils.hasText(apiKeyServiceUrl)) {
            return Mono.error(new IllegalStateException("API Key service URL not configured"));
        }
        String url = apiKeyServiceUrl + VALIDATE_PATH;
        return webClient.post()
                .uri(url)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .headers(h -> {
                    if (StringUtils.hasText(internalKey)) {
                        h.set("X-Internal-Key", internalKey);
                    }
                })
                .bodyValue(Map.of("apiKey", apiKey))
                .retrieve()
                .onStatus(status -> status.is4xxClientError(), res -> Mono.error(new RuntimeException("Invalid API Key")))
                .onStatus(status -> status.is5xxServerError(), res -> Mono.error(new RuntimeException("API Key service error")))
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(5))
                .map(this::mapToResult);
    }

    private ApiKeyValidationResult mapToResult(Map<String, Object> body) {
        Object userIdObj = body.get("userId");
        Object botIdObj = body.get("botId");
        Long userId = userIdObj instanceof Number ? ((Number) userIdObj).longValue() : null;
        String botId = botIdObj != null ? botIdObj.toString() : null;
        return ApiKeyValidationResult.builder()
                .userId(userId)
                .botId(botId)
                .build();
    }
}
