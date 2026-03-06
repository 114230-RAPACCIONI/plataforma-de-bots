package com.tomirapaccioni.botplatform.webhook.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Configuración de una integración externa (ej. Zapier). Credenciales y URL en config (JSON); no hardcodear.
 */
@Entity
@Table(name = "integration_config", indexes = {
    @Index(name = "idx_integration_user_type", columnList = "user_id, type"),
    @Index(name = "idx_integration_active", columnList = "active")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** Tipo de conector: ZAPIER, etc. */
    @Column(name = "type", nullable = false, length = 32)
    private String type;

    /** JSON: url, events[], secret (opcional). Ej. {"url":"https://hooks.zapier.com/...", "events":["message_processed"], "secret":null} */
    @Column(name = "config", nullable = false, columnDefinition = "TEXT")
    private String config;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
