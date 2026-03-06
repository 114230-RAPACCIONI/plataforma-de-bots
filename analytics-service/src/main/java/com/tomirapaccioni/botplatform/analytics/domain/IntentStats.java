package com.tomirapaccioni.botplatform.analytics.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Agregado de intents por usuario/bot/día para analytics.
 */
@Entity
@Table(name = "intent_stats", indexes = {
    @Index(name = "idx_is_user_bot_date", columnList = "user_id, bot_id, aggregate_date")
}, uniqueConstraints = {
    @UniqueConstraint(name = "uk_is_user_bot_date_intent", columnNames = { "user_id", "bot_id", "aggregate_date", "intent" })
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntentStats {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "bot_id", length = 128, nullable = false)
    private String botId;

    @Column(name = "aggregate_date", nullable = false)
    private LocalDate aggregateDate;

    @Column(name = "intent", length = 128, nullable = false)
    private String intent;

    @Column(name = "count", nullable = false)
    @Builder.Default
    private Long count = 1L;
}
