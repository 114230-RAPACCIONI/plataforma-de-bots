package com.tomirapaccioni.botplatform.webhook.application.service;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import com.tomirapaccioni.botplatform.webhook.infrastructure.persistence.WebhookEndpointRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookEndpointService {

    private final WebhookEndpointRepository repository;

    @Transactional
    public WebhookEndpoint create(Long userId, String url, String secret, List<WebhookEventType> events) {
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("Al menos un evento es requerido");
        }
        String effectiveSecret = (secret != null && !secret.isBlank()) ? secret : UUID.randomUUID().toString();
        WebhookEndpoint endpoint = WebhookEndpoint.builder()
                .userId(userId)
                .url(url)
                .secret(effectiveSecret)
                .events(events)
                .active(true)
                .build();
        endpoint = repository.save(endpoint);
        log.info("Webhook endpoint creado: id={}, userId={}, url={}", endpoint.getId(), userId, url);
        return endpoint;
    }

    public List<WebhookEndpoint> findByUserId(Long userId) {
        return repository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(userId);
    }

    public Optional<WebhookEndpoint> findByIdAndUserId(Long id, Long userId) {
        return repository.findByIdAndUserId(id, userId);
    }

    @Transactional
    public boolean deleteByIdAndUserId(Long id, Long userId) {
        Optional<WebhookEndpoint> opt = repository.findByIdAndUserId(id, userId);
        if (opt.isEmpty()) return false;
        repository.delete(opt.get());
        log.info("Webhook endpoint eliminado: id={}, userId={}", id, userId);
        return true;
    }

    public List<WebhookEndpoint> findActiveByUserIdAndEvent(Long userId, WebhookEventType event) {
        return repository.findByUserIdAndActiveTrueAndEventsContaining(userId, event);
    }
}
