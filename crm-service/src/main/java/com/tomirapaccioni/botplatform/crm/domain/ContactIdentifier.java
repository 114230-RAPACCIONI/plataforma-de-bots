package com.tomirapaccioni.botplatform.crm.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Identificador de un contacto en un canal (ej: whatsapp, api, telegram).
 * Resolución de identidad: (channel + external_id) dentro del ámbito (userId, botId).
 */
@Entity
@Table(name = "contact_identifiers", indexes = {
    @Index(name = "idx_ci_contact_id", columnList = "contact_id"),
    @Index(name = "uk_ci_contact_channel_external", columnList = "contact_id, channel, external_id", unique = true)
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactIdentifier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @Column(name = "channel", nullable = false, length = 64)
    private String channel;

    @Column(name = "external_id", nullable = false, length = 255)
    private String externalId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
