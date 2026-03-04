package com.tomirapaccioni.botplatform.crm.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Vincula un contacto con una conversación (del bot-runtime). Permite historial por contacto.
 */
@Entity
@Table(name = "contact_conversations", indexes = {
    @Index(name = "idx_cc_contact_id", columnList = "contact_id"),
    @Index(name = "idx_cc_conversation_id", columnList = "conversation_id"),
    @Index(name = "idx_cc_bot_id", columnList = "bot_id")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @Column(name = "conversation_id", nullable = false, length = 255)
    private String conversationId;

    @Column(name = "bot_id", nullable = false, length = 255)
    private String botId;

    @Column(name = "channel", nullable = false, length = 64)
    private String channel;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @PrePersist
    protected void onCreate() {
        if (startedAt == null) {
            startedAt = LocalDateTime.now();
        }
    }
}
