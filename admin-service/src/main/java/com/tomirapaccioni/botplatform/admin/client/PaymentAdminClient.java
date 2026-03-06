package com.tomirapaccioni.botplatform.admin.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class PaymentAdminClient {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalKey;

    public PaymentAdminClient(RestTemplate restTemplate,
                              @Value("${payment.service.url:http://localhost:8083}") String baseUrl,
                              @Value("${app.internal.key:}") String internalKey) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl.replaceAll("/$", "");
        this.internalKey = internalKey != null ? internalKey : "";
    }

    public ResponseEntity<Map<String, Object>> getStatus() {
        String url = baseUrl + "/api/internal/admin/status";
        HttpHeaders h = new HttpHeaders();
        if (!internalKey.isBlank()) h.set("X-Internal-Key", internalKey);
        return restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(h), new ParameterizedTypeReference<Map<String, Object>>() {});
    }
}
