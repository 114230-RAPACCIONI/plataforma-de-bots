package com.tomirapaccioni.botplatform.webhook.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "webhook_endpoints", indexes = {
    @Index(name = "idx_webhook_user_id", columnList = "user_id"),
    @Index(name = "idx_webhook_active", columnList = "active")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookEndpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "url", nullable = false, length = 2048)
    private String url;

    /**
     * Secret para firmar el payload (HMAC). Almacenado para generar X-Webhook-Signature.
     */
    @Column(name = "secret", length = 512)
    private String secret;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "webhook_endpoint_events", joinColumns = @JoinColumn(name = "webhook_endpoint_id"))
    @Column(name = "event_type", length = 50)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private List<WebhookEventType> events = new ArrayList<>();

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
