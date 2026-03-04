package com.tomirapaccioni.botplatform.crm.infrastructure.persistence;

import com.tomirapaccioni.botplatform.crm.domain.Contact;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    List<Contact> findByUserId(Long userId);

    List<Contact> findByUserIdAndBotId(Long userId, String botId);

    Page<Contact> findByUserId(Long userId, Pageable pageable);

    Page<Contact> findByUserIdAndBotId(Long userId, String botId, Pageable pageable);

    /** Lista contactos del usuario con filtro opcional por botId y canal (vía identificadores). */
    @Query("""
        SELECT DISTINCT c FROM Contact c
        LEFT JOIN c.identifiers i
        WHERE c.userId = :userId
        AND (:botId IS NULL OR c.botId = :botId)
        AND (:channel IS NULL OR i.channel = :channel)
        """)
    Page<Contact> findByUserIdAndOptionalBotIdAndChannel(
        @Param("userId") Long userId,
        @Param("botId") String botId,
        @Param("channel") String channel,
        Pageable pageable
    );
}
