package com.tomirapaccioni.botplatform.webhook.client;

import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class WebhookHttpClient {

    private final RestTemplate restTemplate;

    public WebhookHttpClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public ResponseEntity<String> postJson(String url, String payloadJson, HttpHeaders headers) {
        HttpEntity<String> entity = new HttpEntity<>(payloadJson, headers);
        return restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
    }
}

