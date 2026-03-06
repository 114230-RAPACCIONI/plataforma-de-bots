package com.tomirapaccioni.botplatform.analytics.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Agregado diario de mensajes: por usuario y opcionalmente por bot.
 * Se alimenta desde el consumer de message.responded (y message.received si se añade).
 */
@Entity
@Table(name = "usage_aggregates", indexes = {
    @Index(name = "idx_ua_user_date", columnList = "user_id, aggregate_date")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_ua_user_bot_date", columnNames = { "user_id", "bot_id", "aggregate_date" })
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsageAggregate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "bot_id", length = 128, nullable = false)
    @Builder.Default
    private String botId = "";

    @Column(name = "aggregate_date", nullable = false)
    private LocalDate aggregateDate;

    @Column(name = "message_count", nullable = false)
    @Builder.Default
    private Long messageCount = 0L;

    @Column(name = "total_latency_ms")
    @Builder.Default
    private Long totalLatencyMs = 0L;
}
