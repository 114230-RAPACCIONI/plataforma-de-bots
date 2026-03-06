package com.tomirapaccioni.botplatform.crm.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Lead asociado a un contacto. Etapa, origen, asignado y puntuación.
 */
@Entity
@Table(name = "leads", indexes = {
    @Index(name = "idx_lead_contact_id", columnList = "contact_id"),
    @Index(name = "idx_lead_assigned_to", columnList = "assigned_to"),
    @Index(name = "idx_lead_stage", columnList = "stage")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Lead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @Column(name = "stage", length = 64)
    private String stage;

    @Column(name = "source", length = 128)
    private String source;

    @Column(name = "assigned_to")
    private Long assignedTo;

    @Column(name = "score")
    private Integer score;

    /** JSON flexible (origen, campaña, etc.). */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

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
