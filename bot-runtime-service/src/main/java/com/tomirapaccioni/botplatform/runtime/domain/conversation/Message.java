package com.tomirapaccioni.botplatform.runtime.domain.conversation;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "conversation_message", indexes = {
    @Index(name = "idx_message_context_timestamp", columnList = "conversation_context_id, timestamp")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_context_id", nullable = false)
    private ConversationContext conversationContext;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private MessageRole role;

    @Column(name = "sender", length = 100)
    private String sender;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "metadata", length = 1000)
    private String metadata;

    /**
     * BLOQUE 8 - se agrega AGENT para mensajes enviados por un operador humano
     * desde el Inbox del frontend (replies manuales). Distingue de ASSISTANT
     * (respuesta automatica del bot/IA) en analytics y en webhooks.
     */
    public enum MessageRole { USER, ASSISTANT, SYSTEM, AGENT }
}
