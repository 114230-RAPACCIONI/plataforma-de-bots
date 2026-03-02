package com.tomirapaccioni.botplatform.subscription.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Registro de idempotencia para recordMessage.
 * Evita contar el mismo mensaje dos veces cuando el cliente reintenta.
 */
@Entity
@Table(name = "usage_idempotency", uniqueConstraints = {
    @UniqueConstraint(name = "uk_usage_idempotency_key", columnNames = {"idempotency_key"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageIdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 255)
    private String idempotencyKey;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
