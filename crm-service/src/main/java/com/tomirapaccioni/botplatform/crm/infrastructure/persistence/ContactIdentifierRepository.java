package com.tomirapaccioni.botplatform.crm.infrastructure.persistence;

import com.tomirapaccioni.botplatform.crm.domain.ContactIdentifier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ContactIdentifierRepository extends JpaRepository<ContactIdentifier, Long> {

    /**
     * Resuelve contacto por (userId, botId, channel, externalId).
     * botId puede ser null: coincide cuando ambos son null o iguales.
     */
    @Query("""
        SELECT ci FROM ContactIdentifier ci
        JOIN FETCH ci.contact c
        WHERE c.userId = :userId
        AND ((:botId IS NULL AND c.botId IS NULL) OR c.botId = :botId)
        AND ci.channel = :channel
        AND ci.externalId = :externalId
        """)
    Optional<ContactIdentifier> findByContactUserIdAndContactBotIdAndChannelAndExternalId(
        @Param("userId") Long userId,
        @Param("botId") String botId,
        @Param("channel") String channel,
        @Param("externalId") String externalId
    );

    boolean existsByContactIdAndChannelAndExternalId(Long contactId, String channel, String externalId);
}
