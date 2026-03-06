package com.tomirapaccioni.botplatform.automation.infrastructure.action;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.automation.application.port.ActionExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Acción send_webhook: POST a la URL indicada en config con el payload del evento (o config.payload si se define).
 * Config: { "url": "https://...", "payload": optional override }
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SendWebhookActionExecutor implements ActionExecutor {

    public static final String TYPE = "send_webhook";
    private static final String CONFIG_URL = "url";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public String getActionType() {
        return TYPE;
    }

    @Override
    public boolean execute(Map<String, Object> config, Map<String, Object> eventPayload) {
        if (config == null) return false;
        Object urlObj = config.get(CONFIG_URL);
        if (urlObj == null || urlObj.toString().isBlank()) {
            log.warn("send_webhook: missing config.url");
            return false;
        }
        String url = urlObj.toString();
        Map<String, Object> body = eventPayload != null ? eventPayload : Map.of();
        if (config.containsKey("payload") && config.get("payload") instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> override = (Map<String, Object>) config.get("payload");
            if (override != null && !override.isEmpty()) body = override;
        }
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(json, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                log.debug("send_webhook: POST {} -> {}", url, response.getStatusCode());
                return true;
            }
            log.warn("send_webhook: POST {} -> {}", url, response.getStatusCode());
            return false;
        } catch (JsonProcessingException e) {
            log.warn("send_webhook: serialization error {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("send_webhook: {} {}", url, e.getMessage());
            return false;
        }
    }
}
