package com.tomirapaccioni.botplatform.webhook.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Plantilla de integración preconfigurada (Zapier, Slack, etc.).
 * El usuario "activa" una plantilla proporcionando sus parámetros (URL, etc.)
 * y se crea una IntegrationConfig concreta.
 */
@Entity
@Table(name = "integration_templates", indexes = {
    @Index(name = "idx_template_type", columnList = "type"),
    @Index(name = "idx_template_active", columnList = "active")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Tipo de conector: ZAPIER, SLACK, etc. */
    @Column(name = "type", nullable = false, unique = true, length = 32)
    private String type;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    /** URL de documentación para configurar la integración. */
    @Column(name = "documentation_url", length = 512)
    private String documentationUrl;

    /** Eventos por defecto (JSON array). Ej: ["message_processed","limit_reached"] */
    @Column(name = "default_events", nullable = false, length = 500)
    private String defaultEvents;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
