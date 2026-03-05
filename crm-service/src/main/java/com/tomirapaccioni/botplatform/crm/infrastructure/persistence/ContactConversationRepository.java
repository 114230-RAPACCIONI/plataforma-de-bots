package com.tomirapaccioni.botplatform.crm.infrastructure.persistence;

import com.tomirapaccioni.botplatform.crm.domain.ContactConversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContactConversationRepository extends JpaRepository<ContactConversation, Long> {

    Page<ContactConversation> findByContactIdOrderByStartedAtDesc(Long contactId, Pageable pageable);

    Optional<ContactConversation> findByContactIdAndConversationId(Long contactId, String conversationId);

    /** Para enriquecer webhooks: obtener el contacto asociado a una conversación (para un usuario dado vía filtro en servicio). */
    Optional<ContactConversation> findFirstByConversationId(String conversationId);
}
