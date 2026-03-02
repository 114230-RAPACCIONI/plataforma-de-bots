package com.tomirapaccioni.botplatform.webhook.application.service;

import com.tomirapaccioni.botplatform.webhook.domain.DeliveryStatus;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookDelivery;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.infrastructure.persistence.WebhookDeliveryRepository;
import com.tomirapaccioni.botplatform.webhook.infrastructure.persistence.WebhookEndpointRepository;
import com.tomirapaccioni.botplatform.webhook.infrastructure.signature.HmacSignatureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookDeliveryService {

    private final WebhookEndpointService endpointService;
    private final WebhookEndpointRepository endpointRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final RestTemplate restTemplate;

    @Value("${app.webhook.max-retries:5}")
    private int maxRetries;

    @Value("${app.webhook.initial-retry-seconds:30}")
    private int initialRetrySeconds;

    private static final String SIGNATURE_HEADER = "X-Webhook-Signature";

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
        List<WebhookDelivery> pending = deliveryRepository.findPendingReadyForRetry(LocalDateTime.now());
        for (WebhookDelivery delivery : pending) {
            try {
                attemptDelivery(delivery);
            } catch (Exception e) {
                log.warn("Error procesando entrega {}: {}", delivery.getId(), e.getMessage());
            }
        }
    }

    private void attemptDelivery(WebhookDelivery delivery) {
        WebhookEndpoint endpoint = endpointRepository.findById(delivery.getEndpointId()).orElse(null);
        if (endpoint == null) {
            delivery.setStatus(DeliveryStatus.FAILED);
            delivery.setErrorMessage("Endpoint not found");
            deliveryRepository.save(delivery);
            return;
        }
        String signature = HmacSignatureService.sign(delivery.getPayload(), endpoint.getSecret());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(SIGNATURE_HEADER, signature);
        HttpEntity<String> entity = new HttpEntity<>(delivery.getPayload(), headers);
        try {
            ResponseEntity<String> resp = restTemplate.exchange(endpoint.getUrl(), HttpMethod.POST, entity, String.class);
            delivery.setStatus(DeliveryStatus.SENT);
            delivery.setResponseCode(resp.getStatusCode().value());
            delivery.setSentAt(LocalDateTime.now());
            deliveryRepository.save(delivery);
            log.debug("Webhook entregado: deliveryId={}, endpointId={}, status={}", delivery.getId(), endpoint.getId(), resp.getStatusCode());
        } catch (Exception e) {
            delivery.setRetryCount(delivery.getRetryCount() + 1);
            delivery.setErrorMessage(e.getMessage() != null ? e.getMessage().substring(0, Math.min(1000, e.getMessage().length())) : "Unknown error");
            if (delivery.getRetryCount() >= maxRetries) {
                delivery.setStatus(DeliveryStatus.FAILED);
                delivery.setNextRetryAt(null);
            } else {
                int delaySeconds = initialRetrySeconds * (1 << (delivery.getRetryCount() - 1));
                delivery.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            }
            deliveryRepository.save(delivery);
            log.warn("Webhook entrega fallida: deliveryId={}, retry={}, next={}", delivery.getId(), delivery.getRetryCount(), delivery.getNextRetryAt());
        }
    }

    private String jsonPayload(WebhookEventType eventType, Map<String, Object> payload) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(
                    Map.of("event", eventType.name(), "payload", payload != null ? payload : Map.of(), "timestamp", LocalDateTime.now().toString()));
        } catch (Exception e) {
            return "{\"event\":\"" + eventType.name() + "\",\"payload\":{},\"timestamp\":\"" + LocalDateTime.now() + "\"}";
        }
    }

    public List<WebhookDelivery> getDeliveriesByEndpointId(Long endpointId, int limit) {
        return deliveryRepository.findByEndpointIdOrderByCreatedAtDesc(endpointId, org.springframework.data.domain.PageRequest.of(0, Math.min(limit, 100)));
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
        delivery.setNextRetryAt(LocalDateTime.now());
        deliveryRepository.save(delivery);
        log.info("Webhook delivery manual retry: deliveryId={}, userId={}", deliveryId, userId);
        return true;
    }
}
