package com.tomirapaccioni.botplatform.crm.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

import java.time.LocalDateTime;

/**
 * Contacto del CRM. Pertenece a un usuario/organización y opcionalmente a un bot.
 * Se vincula con identificadores por canal (channel + external_id) y con conversaciones.
 */
@Entity
@Table(name = "contacts", indexes = {
    @Index(name = "idx_contact_user_id", columnList = "user_id"),
    @Index(name = "idx_contact_bot_id", columnList = "bot_id")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Contact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "bot_id", length = 255)
    private String botId;

    @Column(name = "display_name", length = 255)
    private String displayName;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "phone", length = 64)
    private String phone;

    /** JSON flexible para atributos adicionales (tags, origen, etc.). */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @OneToMany(mappedBy = "contact", fetch = FetchType.LAZY, cascade = {})
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<ContactIdentifier> identifiers = new ArrayList<>();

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
