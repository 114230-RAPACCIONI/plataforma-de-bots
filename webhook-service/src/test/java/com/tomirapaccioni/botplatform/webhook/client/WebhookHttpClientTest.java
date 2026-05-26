package com.tomirapaccioni.botplatform.webhook.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("WebhookHttpClient")
class WebhookHttpClientTest {

    @Test
    @DisplayName("postJson - delega en RestTemplate.exchange")
    void postJson_delegatesToRestTemplate() {
        // Given
        RestTemplate restTemplate = mock(RestTemplate.class);
        WebhookHttpClient client = new WebhookHttpClient(restTemplate);
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-Webhook-Signature", "sha256=abc");
        when(restTemplate.exchange(eq("https://example.com"), eq(HttpMethod.POST), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("ok", HttpStatus.OK));

        // When
        ResponseEntity<String> resp = client.postJson("https://example.com", "{\"x\":1}", headers);

        // Then
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isEqualTo("ok");

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq("https://example.com"), eq(HttpMethod.POST), entityCaptor.capture(), eq(String.class));
        assertThat(entityCaptor.getValue().getHeaders().getFirst("X-Webhook-Signature")).isEqualTo("sha256=abc");
        assertThat(entityCaptor.getValue().getBody()).isEqualTo("{\"x\":1}");
    }
}

