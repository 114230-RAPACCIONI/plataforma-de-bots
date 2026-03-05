package com.tomirapaccioni.botplatform.automation.infrastructure.action;

import com.tomirapaccioni.botplatform.automation.application.port.ActionExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Acción send_email: envía un email vía notification-service.
 * Config: { "template": "welcome"|"message-limit"|..., "to": "email", ... (campos del template) }
 * Requiere app.notification.url y X-Internal-Key para notification-service.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SendEmailActionExecutor implements ActionExecutor {

    public static final String TYPE = "send_email";
    private static final String CONFIG_TEMPLATE = "template";
    private static final String CONFIG_TO = "to";

    private final RestTemplate restTemplate;

    @Value("${app.notification.url:}")
    private String notificationBaseUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    @Override
    public String getActionType() {
        return TYPE;
    }

    @Override
    public boolean execute(Map<String, Object> config, Map<String, Object> eventPayload) {
        if (config == null || notificationBaseUrl == null || notificationBaseUrl.isBlank()) {
            log.warn("send_email: missing config or app.notification.url");
            return false;
        }
        Object templateObj = config.get(CONFIG_TEMPLATE);
        Object toObj = config.get(CONFIG_TO);
        if (templateObj == null || toObj == null || toObj.toString().isBlank()) {
            log.warn("send_email: config must include template and to");
            return false;
        }
        String template = templateObj.toString().toLowerCase();
        String path = switch (template) {
            case "welcome" -> "/api/notifications/welcome";
            case "message-limit" -> "/api/notifications/message-limit";
            default -> null;
        };
        if (path == null) {
            log.warn("send_email: unsupported template {}", template);
            return false;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (internalKey != null && !internalKey.isBlank()) {
                headers.set("X-Internal-Key", internalKey);
            }
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(config, headers);
            String url = notificationBaseUrl.replaceAll("/$", "") + path;
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                log.debug("send_email: {} -> {}", template, response.getStatusCode());
                return true;
            }
            log.warn("send_email: {} -> {}", template, response.getStatusCode());
            return false;
        } catch (Exception e) {
            log.warn("send_email: {} {}", template, e.getMessage());
            return false;
        }
    }
}
