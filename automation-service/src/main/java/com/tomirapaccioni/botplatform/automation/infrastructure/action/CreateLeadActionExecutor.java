package com.tomirapaccioni.botplatform.automation.infrastructure.action;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.HashMap;
import java.util.Map;

/**
 * Acción create_lead: crea un lead en crm-service para el contacto indicado en el payload.
 * Config: { "stage": "new", "source": "bot" } (opcional).
 * eventPayload debe contener contactId y userId (p. ej. desde evento contact.linked).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CreateLeadActionExecutor implements ActionExecutor {

    public static final String TYPE = "create_lead";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.crm.url:}")
    private String crmUrl;

    @Value("${app.internal.key:}")
    private String internalKey;

    @Override
    public String getActionType() {
        return TYPE;
    }

    @Override
    public boolean execute(Map<String, Object> config, Map<String, Object> eventPayload) {
        if (crmUrl == null || crmUrl.isBlank()) {
            log.warn("create_lead: app.crm.url not configured");
            return false;
        }
        Object contactIdObj = eventPayload != null ? eventPayload.get("contactId") : null;
        Object userIdObj = eventPayload != null ? eventPayload.get("userId") : null;
        if (contactIdObj == null || userIdObj == null) {
            log.warn("create_lead: eventPayload must contain contactId and userId");
            return false;
        }
        Long contactId = toLong(contactIdObj);
        Long userId = toLong(userIdObj);
        if (contactId == null || userId == null) {
            log.warn("create_lead: contactId and userId must be numeric");
            return false;
        }
        Map<String, Object> body = new HashMap<>();
        body.put("contactId", contactId);
        body.put("userId", userId);
        if (config != null) {
            if (config.get("stage") != null) body.put("stage", config.get("stage").toString());
            if (config.get("source") != null) body.put("source", config.get("source").toString());
            if (config.get("assignedTo") != null) body.put("assignedTo", toLong(config.get("assignedTo")));
        }
        if (!body.containsKey("stage")) body.put("stage", "new");
        String url = crmUrl.replaceAll("/$", "") + "/api/internal/crm/leads";
        try {
            String json = objectMapper.writeValueAsString(body);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            if (internalKey != null && !internalKey.isBlank()) {
                headers.set("X-Internal-Key", internalKey);
            }
            HttpEntity<String> entity = new HttpEntity<>(json, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(url, entity, String.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                log.debug("create_lead: POST {} -> {}", url, response.getStatusCode());
                return true;
            }
            log.warn("create_lead: POST {} -> {}", url, response.getStatusCode());
            return false;
        } catch (Exception e) {
            log.warn("create_lead: {} {}", url, e.getMessage());
            return false;
        }
    }

    private static Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        try {
            return Long.parseLong(o.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
