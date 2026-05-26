package com.tomirapaccioni.botplatform.webhook.repository;

import com.tomirapaccioni.botplatform.webhook.domain.WebhookDelivery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {

    boolean existsByEndpointIdAndEventId(Long endpointId, String eventId);

    List<WebhookDelivery> findByEndpointIdOrderByCreatedAtDesc(Long endpointId, Pageable pageable);

    @Query("SELECT d FROM WebhookDelivery d WHERE d.status = 'PENDING' AND (d.nextRetryAt IS NULL OR d.nextRetryAt <= :now)")
    List<WebhookDelivery> findPendingReadyForRetry(@Param("now") LocalDateTime now);
}

