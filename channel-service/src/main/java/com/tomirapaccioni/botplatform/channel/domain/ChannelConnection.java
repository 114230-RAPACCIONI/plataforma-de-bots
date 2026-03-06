package com.tomirapaccioni.botplatform.channel.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Conexión de un bot a un canal (Telegram, WhatsApp, etc.).
 * Resuelve botId y userId para webhooks entrantes.
 */
@Entity
@Table(name = "channel_connection", uniqueConstraints = @UniqueConstraint(columnNames = {"bot_id", "channel_type"}))
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChannelConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "bot_id", nullable = false, length = 100)
    private String botId;

    @Column(name = "channel_type", nullable = false, length = 50)
    private String channelType;

    /** Credenciales en JSON (ej. {"botToken":"123:ABC"} para Telegram). Sin cifrar en Fase 1. */
    @Column(name = "credentials", nullable = false, length = 2000)
    private String credentials;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "CONNECTED";

    @Column(name = "external_channel_id", length = 255)
    private String externalChannelId;
}
