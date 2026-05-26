package com.tomirapaccioni.botplatform.botcatalog.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Versión publicada del bot. El runtime usa la versión publicada (Bot.publishedVersionId).
 * Config se guarda como snapshot en columnas para evitar dependencias con Bot.
 */
@Entity
@Table(name = "bot_versions", indexes = {
    @Index(name = "idx_bot_version_bot_id", columnList = "bot_id"),
    @Index(name = "idx_bot_version_bot_status", columnList = "bot_id, status")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BotVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bot_id", nullable = false, length = 100)
    private String botId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BotVersionStatus status;

    @Column(name = "version_system_prompt", length = 2000)
    private String systemPrompt;

    @Column(name = "version_temperature")
    private Double temperature;

    @Column(name = "version_max_tokens")
    private Integer maxTokens;

    @Column(name = "version_model", length = 100)
    private String model;

    @Column(name = "version_maintain_context")
    private Boolean maintainContext;

    @Column(name = "version_max_context_messages")
    private Integer maxContextMessages;

    @Column(name = "version_rag_enabled")
    private Boolean ragEnabled;

    @Column(name = "version_rag_top_k")
    private Integer ragTopK;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    /** Convierte a BotConfig para el runtime. */
    public BotConfig toBotConfig() {
        return BotConfig.builder()
                .systemPrompt(systemPrompt)
                .temperature(temperature)
                .maxTokens(maxTokens)
                .model(model)
                .maintainContext(maintainContext != null ? maintainContext : true)
                .maxContextMessages(maxContextMessages)
                .ragEnabled(ragEnabled != null ? ragEnabled : false)
                .ragTopK(ragTopK != null ? ragTopK : 5)
                .build();
    }

    /** Crea BotVersion desde BotConfig. */
    public static BotVersion fromConfig(String botId, int versionNumber, BotVersionStatus status, BotConfig config) {
        if (config == null) config = BotConfig.builder().build();
        return BotVersion.builder()
                .botId(botId)
                .versionNumber(versionNumber)
                .status(status)
                .systemPrompt(config.getSystemPrompt())
                .temperature(config.getTemperature())
                .maxTokens(config.getMaxTokens())
                .model(config.getModel())
                .maintainContext(config.getMaintainContext())
                .maxContextMessages(config.getMaxContextMessages())
                .ragEnabled(config.getRagEnabled())
                .ragTopK(config.getRagTopK())
                .build();
    }
}
