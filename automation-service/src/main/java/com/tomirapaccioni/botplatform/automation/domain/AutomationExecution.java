package com.tomirapaccioni.botplatform.automation.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Registro de ejecución de una regla para un evento. Idempotencia: (event_id, rule_id) único.
 */
@Entity
@Table(name = "automation_executions", indexes = {
    @Index(name = "idx_ae_rule_id", columnList = "rule_id"),
    @Index(name = "idx_ae_event_rule", columnList = "event_id, rule_id", unique = true),
    @Index(name = "idx_ae_status", columnList = "status")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", nullable = false)
    private Long ruleId;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private ExecutionStatus status = ExecutionStatus.PENDING;

    @Column(name = "executed_at")
    private LocalDateTime executedAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    public enum ExecutionStatus {
        PENDING,
        SUCCESS,
        FAILED
    }
}
