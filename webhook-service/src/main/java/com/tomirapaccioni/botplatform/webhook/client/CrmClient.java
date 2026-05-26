package com.tomirapaccioni.botplatform.webhook.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.Optional;

/**
 * Cliente opcional al CRM para enriquecer payloads de webhook con contact_id.
 * Si app.crm.url no está configurada, no se realizan llamadas.
 */
@Slf4j
@Component
public class CrmClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalKey;

    public CrmClient(RestTemplate restTemplate,
                     @Value("${app.crm.url:}") String baseUrl,
                     @Value("${app.internal.key:}") String internalKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl != null ? baseUrl.trim() : "";
        this.internalKey = internalKey != null ? internalKey : "";
    }

    /**
     * Obtiene el contactId asociado a la conversación para el usuario. Vacío si CRM no configurado o no hay enlace.
     */
    public Optional<Long> getContactIdByConversation(Long userId, String conversationId) {
        if (baseUrl.isEmpty() || userId == null || conversationId == null || conversationId.isBlank()) {
            return Optional.empty();
        }
        try {
            String url = baseUrl + "/api/internal/crm/conversations/" + conversationId + "/contact?userId=" + userId;
            HttpHeaders headers = new HttpHeaders();
            if (!internalKey.isBlank()) {
                headers.set("X-Internal-Key", internalKey);
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> body = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), Map.class).getBody();
            if (body != null && body.containsKey("contactId")) {
                Object id = body.get("contactId");
                if (id instanceof Number) return Optional.of(((Number) id).longValue());
            }
        } catch (Exception e) {
            log.debug("CRM contact by conversation: {} (no enlace o CRM no disponible)", e.getMessage());
        }
        return Optional.empty();
    }
}
