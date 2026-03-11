package com.tomirapaccioni.botplatform.crm.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Definición de un campo personalizado por usuario (contacto o lead).
 * La UI usa estas definiciones para mostrar formularios dinámicos; los valores se guardan en metadata (JSON) de Contact/Lead.
 */
@Entity
@Table(name = "custom_field_definitions", indexes = {
    @Index(name = "idx_cfd_user_scope", columnList = "user_id, scope"),
    @Index(name = "idx_cfd_user_scope_key", columnList = "user_id, scope, field_key", unique = true)
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomFieldDefinition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 16)
    private CustomFieldScope scope;

    /** Clave interna (ej. "empresa", "interes"). Única por usuario y scope. */
    @Column(name = "field_key", nullable = false, length = 64)
    private String fieldKey;

    @Column(name = "label", nullable = false, length = 128)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false, length = 16)
    private CustomFieldType fieldType;

    @Column(name = "required", nullable = false)
    @Builder.Default
    private Boolean required = false;

    /** Para SELECT: JSON array de opciones, ej. ["Opción A","Opción B"]. */
    @Column(name = "options", columnDefinition = "TEXT")
    private String options;

    @Column(name = "position", nullable = false)
    @Builder.Default
    private Integer position = 0;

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
