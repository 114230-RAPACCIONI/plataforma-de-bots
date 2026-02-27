package com.tomirapaccioni.botplatform.webhook.infrastructure.persistence;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookEndpoint;
import com.tomirapaccioni.botplatform.webhook.domain.WebhookEventType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, Long> {

    List<WebhookEndpoint> findByUserIdAndActiveTrueOrderByCreatedAtDesc(Long userId);

    Optional<WebhookEndpoint> findByIdAndUserId(Long id, Long userId);

    List<WebhookEndpoint> findByUserIdAndActiveTrueAndEventsContaining(Long userId, WebhookEventType event);
}
