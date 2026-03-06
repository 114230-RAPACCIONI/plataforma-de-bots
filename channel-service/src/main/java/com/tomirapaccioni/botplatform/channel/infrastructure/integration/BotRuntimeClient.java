package com.tomirapaccioni.botplatform.channel.infrastructure.integration;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Cliente para invocar bot-runtime (endpoint interno process-channel-message).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BotRuntimeClient {

    private final RestTemplate restTemplate;

    @Value("${app.bot-runtime.url:}")
    private String botRuntimeUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    /**
     * Envía el mensaje normalizado a bot-runtime para procesamiento.
     *
     * @param request BotMessageRequest
     * @return Map con success, message, errorMessage, etc. o null si falla
     */
    public Map<String, Object> processChannelMessage(BotMessageRequest request) {
        if (botRuntimeUrl == null || botRuntimeUrl.isBlank()) {
            log.warn("Bot runtime URL no configurada");
            return null;
        }
        String url = botRuntimeUrl.replaceAll("/$", "") + "/api/internal/bot/process-channel-message";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (internalKey != null && !internalKey.isBlank()) {
            headers.set("X-Internal-Key", internalKey);
        }
        try {
            ResponseEntity<Map> resp = restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<>(request, headers), Map.class);
            return resp.getBody();
        } catch (Exception e) {
            log.error("Error llamando a bot-runtime: {}", e.getMessage());
            return null;
        }
    }
}
