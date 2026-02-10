package com.tomirapaccioni.botplatform.runtime.infrastructure.persistence;

import com.tomirapaccioni.botplatform.runtime.domain.conversation.ConversationContext;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationContextRepository extends JpaRepository<ConversationContext, Long> {

    @EntityGraph(attributePaths = "messages")
    Optional<ConversationContext> findBySessionId(String sessionId);

    List<ConversationContext> findByUserId(String userId);

    List<ConversationContext> findByLastActivityBefore(LocalDateTime date);
}
