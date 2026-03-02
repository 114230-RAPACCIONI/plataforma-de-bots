package com.tomirapaccioni.botplatform.webhook.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tomirapaccioni.botplatform.webhook.client.WebhookHttpClient;
import com.tomirapaccioni.botplatform.webhook.config.WebhookRetryProperties;
import com.tomirapaccioni.botplatform.webhook.domain.DeliveryStatus;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookDelivery;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookDeliveryRepository;
import com.tomirapaccioni.botplatform.webhook.repository.WebhookEndpointRepository;
import com.tomirapaccioni.botplatform.webhook.service.signature.SignatureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookDeliveryService {

    private static final String SIGNATURE_HEADER = "X-Webhook-Signature";

    private final WebhookEndpointService endpointService;
    private final WebhookEndpointRepository endpointRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookHttpClient webhookHttpClient;
    private final SignatureService signatureService;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final WebhookRetryProperties retryProperties;

    /**
     * Dispara un evento: crea entregas PENDING para cada endpoint suscrito. No bloquea; las envía el scheduler.
     */
    @Transactional
    public void dispatchEvent(Long userId, WebhookEventType eventType, Map<String, Object> payload) {
        if (userId == null || eventType == null || payload == null) return;
        List<WebhookEndpoint> endpoints = endpointService.findActiveByUserIdAndEvent(userId, eventType);
        String payloadJson = jsonPayload(eventType, payload);
        for (WebhookEndpoint ep : endpoints) {
            WebhookDelivery delivery = WebhookDelivery.builder()
                    .endpointId(ep.getId())
                    .eventType(eventType)
                    .payload(payloadJson)
                    .status(DeliveryStatus.PENDING)
                    .retryCount(0)
                    .build();
            deliveryRepository.save(delivery);
        }
        if (!endpoints.isEmpty()) {
            log.debug("Webhook dispatch: event={}, userId={}, endpoints={}", eventType, userId, endpoints.size());
        }
    }

    @Scheduled(fixedDelayString = "${app.webhook.process-interval-ms:10000}")
    @Transactional
    public void processPendingDeliveries() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<WebhookDelivery> pending = deliveryRepository.findPendingReadyForRetry(now);
        for (WebhookDelivery delivery : pending) {
            try {
                attemptDelivery(delivery, now);
            } catch (Exception e) {
                log.warn("Error procesando entrega {}: {}", delivery.getId(), e.getMessage());
            }
        }
    }

    void attemptDelivery(WebhookDelivery delivery, LocalDateTime now) {
        WebhookEndpoint endpoint = endpointRepository.findById(delivery.getEndpointId()).orElse(null);
        if (endpoint == null) {
            markFailed(delivery, "Endpoint not found");
            return;
        }

        HttpHeaders headers = buildHeaders(delivery.getPayload(), endpoint.getSecret());

        try {
            ResponseEntity<String> resp = webhookHttpClient.postJson(endpoint.getUrl(), delivery.getPayload(), headers);
            markSent(delivery, resp, now);
            log.debug("Webhook entregado: deliveryId={}, endpointId={}, status={}", delivery.getId(), endpoint.getId(), resp.getStatusCode());
        } catch (Exception e) {
            markRetryOrFail(delivery, e, now);
            log.warn("Webhook entrega fallida: deliveryId={}, retry={}, next={}", delivery.getId(), delivery.getRetryCount(), delivery.getNextRetryAt());
        }
    }

    private HttpHeaders buildHeaders(String payload, String endpointSecret) {
        String signature = signatureService.sign(payload, endpointSecret);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(SIGNATURE_HEADER, signature);
        return headers;
    }

    private void markFailed(WebhookDelivery delivery, String errorMessage) {
        delivery.setStatus(DeliveryStatus.FAILED);
        delivery.setErrorMessage(truncateError(errorMessage));
        deliveryRepository.save(delivery);
    }

    private void markSent(WebhookDelivery delivery, ResponseEntity<String> resp, LocalDateTime now) {
        delivery.setStatus(DeliveryStatus.SENT);
        delivery.setResponseCode(resp.getStatusCode().value());
        delivery.setSentAt(now);
        deliveryRepository.save(delivery);
    }

    private void markRetryOrFail(WebhookDelivery delivery, Exception e, LocalDateTime now) {
        delivery.setRetryCount(delivery.getRetryCount() + 1);
        delivery.setErrorMessage(truncateError(e.getMessage()));

        if (delivery.getRetryCount() >= retryProperties.getMaxRetries()) {
            delivery.setStatus(DeliveryStatus.FAILED);
            delivery.setNextRetryAt(null);
        } else {
            delivery.setStatus(DeliveryStatus.PENDING);
            delivery.setNextRetryAt(now.plusSeconds(retryDelaySeconds(delivery.getRetryCount())));
        }
        deliveryRepository.save(delivery);
    }

    private int retryDelaySeconds(int retryCount) {
        return retryProperties.getInitialRetrySeconds() * (1 << (retryCount - 1));
    }

    private String truncateError(String msg) {
        if (msg == null || msg.isBlank()) return "Unknown error";
        return msg.substring(0, Math.min(1000, msg.length()));
    }

    String jsonPayload(WebhookEventType eventType, Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(
                    Map.of(
                            "event", eventType.name(),
                            "payload", payload != null ? payload : Map.of(),
                            "timestamp", LocalDateTime.now(clock).toString()
                    )
            );
        } catch (Exception e) {
            return "{\"event\":\"" + eventType.name() + "\",\"payload\":{},\"timestamp\":\"" + LocalDateTime.now(clock) + "\"}";
        }
    }

    public List<WebhookDelivery> getDeliveriesByEndpointId(Long endpointId, int limit) {
        return deliveryRepository.findByEndpointIdOrderByCreatedAtDesc(endpointId, PageRequest.of(0, Math.min(limit, 100)));
    }

    /**
     * Reintento manual: pone la entrega en PENDING con nextRetryAt=now para que el scheduler la reenvíe.
     * Solo permitido para entregas FAILED y si el endpoint pertenece al usuario.
     */
    @Transactional
    public boolean retryDelivery(Long deliveryId, Long userId) {
        if (deliveryId == null || userId == null) return false;
        WebhookDelivery delivery = deliveryRepository.findById(deliveryId).orElse(null);
        if (delivery == null || delivery.getStatus() != DeliveryStatus.FAILED) return false;
        if (endpointService.findByIdAndUserId(delivery.getEndpointId(), userId).isEmpty()) return false;
        delivery.setStatus(DeliveryStatus.PENDING);
        delivery.setNextRetryAt(LocalDateTime.now(clock));
        deliveryRepository.save(delivery);
        log.info("Webhook delivery manual retry: deliveryId={}, userId={}", deliveryId, userId);
        return true;
    }
}

