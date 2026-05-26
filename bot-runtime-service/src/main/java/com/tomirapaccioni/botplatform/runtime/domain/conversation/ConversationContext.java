package com.tomirapaccioni.botplatform.runtime.domain.conversation;

import com.tomirapaccioni.botplatform.runtime.infrastructure.persistence.JsonMapConverter;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "conversation_context", indexes = {
    @Index(name = "idx_context_session_id", columnList = "session_id", unique = true),
    @Index(name = "idx_context_user_id", columnList = "user_id"),
    @Index(name = "idx_context_last_activity", columnList = "last_activity"),
    @Index(name = "idx_context_closed_at", columnList = "closed_at")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConversationContext {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 255)
    private String sessionId;

    @Column(name = "bot_id", nullable = false, length = 100)
    private String botId;

    @Column(name = "user_id", nullable = false, length = 100)
    private String userId;

    @OneToMany(mappedBy = "conversationContext", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("timestamp ASC")
    @Builder.Default
    private List<Message> messages = new ArrayList<>();

    @Convert(converter = JsonMapConverter.class)
    @Column(name = "context_variables", columnDefinition = "TEXT")
    @Builder.Default
    private Map<String, Object> contextVariables = new HashMap<>();

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "last_activity", nullable = false)
    private LocalDateTime lastActivity;

    @Column(name = "state", length = 50)
    private String state;

    /**
     * BLOQUE 8 - tracking de cierre.
     * NULL = conversacion activa. NOT NULL = conversacion cerrada.
     * Se setea por inactividad (ConversationCleanupScheduler) o por
     * cierre explicito (intent "goodbye", operador humano, etc).
     */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    /**
     * Razon del cierre: INACTIVITY | EXPLICIT | OPERATOR | INTENT_GOODBYE.
     * NULL si la conversacion sigue activa.
     */
    @Column(name = "close_reason", length = 50)
    private String closeReason;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public void addMessage(Message message) {
        if (this.messages == null) this.messages = new ArrayList<>();
        message.setConversationContext(this);
        this.messages.add(message);
        this.lastActivity = message.getTimestamp();
    }

    public List<Message> getLastMessages(int count) {
        if (messages == null || messages.isEmpty()) return new ArrayList<>();
        int start = Math.max(0, messages.size() - count);
        return new ArrayList<>(messages.subList(start, messages.size()));
    }

    public void setContextVariable(String key, Object value) {
        if (this.contextVariables == null) this.contextVariables = new HashMap<>();
        else if (!(this.contextVariables instanceof HashMap)) this.contextVariables = new HashMap<>(this.contextVariables);
        ((HashMap<String, Object>) this.contextVariables).put(key, value);
    }

    public Object getContextVariable(String key) {
        return contextVariables != null ? contextVariables.get(key) : null;
    }
}
