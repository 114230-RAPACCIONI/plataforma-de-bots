package com.tomirapaccioni.botplatform.runtime.infrastructure.persistence;

import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationContextRepository extends JpaRepository<ConversationContext, Long> {

    @EntityGraph(attributePaths = "messages")
    Optional<ConversationContext> findBySessionId(String sessionId);

    @EntityGraph(attributePaths = "messages")
    Optional<ConversationContext> findBySessionIdAndUserId(String sessionId, String userId);

    List<ConversationContext> findByUserId(String userId);

    @EntityGraph(attributePaths = "messages")
    @Query("SELECT c FROM ConversationContext c WHERE c.userId = :userId")
    List<ConversationContext> findByUserIdWithMessages(@Param("userId") String userId);

    List<ConversationContext> findByLastActivityBefore(LocalDateTime date);

    /**
     * BLOQUE 8 - busca conversaciones activas (closedAt IS NULL) cuya
     * ultima actividad sea anterior a {@code cutoff}. Usado por
     * {@code ConversationCleanupScheduler} para cerrarlas por inactividad.
     */
    @Query("SELECT c FROM ConversationContext c "
        + "WHERE c.closedAt IS NULL AND c.lastActivity < :cutoff")
    List<ConversationContext> findActiveInactiveBefore(@Param("cutoff") LocalDateTime cutoff);
}
