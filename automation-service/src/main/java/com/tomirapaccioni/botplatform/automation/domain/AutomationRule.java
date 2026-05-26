package com.tomirapaccioni.botplatform.automation.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Regla de automatización: ante un evento (trigger) se ejecutan unas acciones.
 * trigger_filters y actions son JSON (ej. {"botId":"b1"}, [{"type":"send_webhook","config":{"url":"..."}}]).
 */
@Entity
@Table(name = "automation_rules", indexes = {
    @Index(name = "idx_ar_user_id", columnList = "user_id"),
    @Index(name = "idx_ar_trigger_active", columnList = "trigger_event_type, active")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "trigger_event_type", nullable = false, length = 64)
    private String triggerEventType;

    /** JSON: filtros opcionales (botId, channel, etc.). Ej. {"botId":"b1"} */
    @Column(name = "trigger_filters", columnDefinition = "TEXT")
    private String triggerFilters;

    /** JSON: lista de acciones. Ej. [{"type":"send_webhook","config":{"url":"https://..."}}] */
    @Column(name = "actions", nullable = false, columnDefinition = "TEXT")
    private String actions;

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
