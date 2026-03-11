package com.tomirapaccioni.botplatform.crm.application.service;

import com.tomirapaccioni.botplatform.crm.application.dto.ContactConversationResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.LinkConversationRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.ResolveContactRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.UpdateContactRequest;
import com.tomirapaccioni.botplatform.crm.application.port.ContactLinkedEventPublisher;
import com.tomirapaccioni.botplatform.crm.domain.Contact;
import com.tomirapaccioni.botplatform.crm.domain.ContactConversation;
import com.tomirapaccioni.botplatform.crm.domain.ContactIdentifier;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactConversationRepository;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactIdentifierRepository;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Lógica de aplicación CRM: resolución de contacto por (channel + external_id) y enlace conversación–contacto.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContactApplicationService {

    private final ContactRepository contactRepository;
    private final ContactIdentifierRepository contactIdentifierRepository;
    private final ContactConversationRepository contactConversationRepository;
    private final ContactLinkedEventPublisher contactLinkedEventPublisher;

    /**
     * Actualiza un contacto del usuario (displayName, email, phone, metadata).
     */
    @Transactional
    public Optional<ContactResponse> updateContact(Long contactId, Long userId, com.tomirapaccioni.botplatform.crm.application.dto.UpdateContactRequest request) {
        if (userId == null || request == null) return Optional.empty();
        return contactRepository.findById(contactId)
                .filter(c -> userId.equals(c.getUserId()))
                .map(c -> {
                    if (request.getDisplayName() != null) c.setDisplayName(request.getDisplayName());
                    if (request.getEmail() != null) c.setEmail(request.getEmail());
                    if (request.getPhone() != null) c.setPhone(request.getPhone());
                    if (request.getMetadata() != null) c.setMetadata(request.getMetadata());
                    return contactRepository.save(c);
                })
                .map(this::toResponse);
    }

    /**
     * Obtiene un contacto existente por (userId, botId, channel, externalId) o lo crea con los datos opcionales.
     */
    @Transactional
    public ContactResponse getOrCreateContact(ResolveContactRequest request) {
        if (request.getUserId() == null || isBlank(request.getChannel()) || isBlank(request.getExternalId())) {
            throw new IllegalArgumentException("userId, channel y externalId son obligatorios");
        }
        Optional<ContactIdentifier> existing = contactIdentifierRepository
            .findByContactUserIdAndContactBotIdAndChannelAndExternalId(
                request.getUserId(),
                request.getBotId(),
                request.getChannel(),
                request.getExternalId()
            );
        if (existing.isPresent()) {
            Contact c = existing.get().getContact();
            return toResponse(c);
        }
        Contact contact = Contact.builder()
            .userId(request.getUserId())
            .botId(request.getBotId())
            .displayName(request.getDisplayName())
            .email(request.getEmail())
            .phone(request.getPhone())
            .build();
        contact = contactRepository.save(contact);
        ContactIdentifier identifier = ContactIdentifier.builder()
            .contact(contact)
            .channel(request.getChannel())
            .externalId(request.getExternalId())
            .build();
        contactIdentifierRepository.save(identifier);
        log.debug("Contacto creado: id={} userId={} channel={} externalId={}", contact.getId(), contact.getUserId(), request.getChannel(), request.getExternalId());
        return toResponse(contact);
    }

    /**
     * Vincula una conversación a un contacto. Si ya existe el enlace para (contactId, conversationId), no duplica.
     */
    @Transactional
    public void linkConversation(LinkConversationRequest request) {
        if (request.getContactId() == null || isBlank(request.getConversationId()) || isBlank(request.getBotId()) || isBlank(request.getChannel())) {
            throw new IllegalArgumentException("contactId, conversationId, botId y channel son obligatorios");
        }
        Contact contact = contactRepository.findById(request.getContactId())
            .orElseThrow(() -> new IllegalArgumentException("Contacto no encontrado: " + request.getContactId()));
        Optional<ContactConversation> existing = contactConversationRepository.findByContactIdAndConversationId(contact.getId(), request.getConversationId());
        if (existing.isPresent()) {
            log.debug("Conversación ya enlazada: contactId={} conversationId={}", request.getContactId(), request.getConversationId());
            return;
        }
        ContactConversation cc = ContactConversation.builder()
            .contact(contact)
            .conversationId(request.getConversationId())
            .botId(request.getBotId())
            .channel(request.getChannel())
            .build();
        contactConversationRepository.save(cc);
        contactLinkedEventPublisher.publishContactLinked(contact.getUserId(), contact.getId(), request.getConversationId());
        log.debug("Conversación enlazada: contactId={} conversationId={} botId={}", contact.getId(), request.getConversationId(), request.getBotId());
    }

    public Optional<ContactResponse> getContactById(Long contactId) {
        return contactRepository.findById(contactId).map(this::toResponse);
    }

    /**
     * Lista contactos del usuario con paginación y filtros opcionales (botId, channel).
     */
    public Page<ContactResponse> listContactsForUser(Long userId, Pageable pageable, String botId, String channel) {
        if (userId == null) {
            throw new IllegalArgumentException("userId es obligatorio");
        }
        Page<Contact> page = contactRepository.findByUserIdAndOptionalBotIdAndChannel(userId, botId, channel, pageable);
        return page.map(this::toResponse);
    }

    /**
     * Obtiene un contacto por id solo si pertenece al usuario (para APIs públicas con JWT).
     */
    public Optional<ContactResponse> getContactByIdForUser(Long contactId, Long userId) {
        if (userId == null) return Optional.empty();
        return contactRepository.findById(contactId)
                .filter(c -> userId.equals(c.getUserId()))
                .map(this::toResponse);
    }

    /**
     * Obtiene el contactId asociado a una conversación si el contacto pertenece al usuario (para enriquecer webhooks).
     */
    public Optional<Long> getContactIdByConversationId(Long userId, String conversationId) {
        if (userId == null || conversationId == null || conversationId.isBlank()) return Optional.empty();
        return contactConversationRepository.findFirstByConversationId(conversationId)
                .filter(cc -> cc.getContact() != null && userId.equals(cc.getContact().getUserId()))
                .map(cc -> cc.getContact().getId());
    }

    /**
     * Lista conversaciones de un contacto; solo si el contacto pertenece al usuario.
     */
    public Page<ContactConversationResponse> listConversationsForContact(Long contactId, Long userId, Pageable pageable) {
        if (userId == null) {
            throw new IllegalArgumentException("userId es obligatorio");
        }
        Optional<Contact> contact = contactRepository.findById(contactId).filter(c -> userId.equals(c.getUserId()));
        if (contact.isEmpty()) {
            return Page.empty(pageable);
        }
        return contactConversationRepository.findByContactIdOrderByStartedAtDesc(contactId, pageable)
                .map(this::toConversationResponse);
    }

    private ContactConversationResponse toConversationResponse(ContactConversation cc) {
        return ContactConversationResponse.builder()
                .id(cc.getId())
                .conversationId(cc.getConversationId())
                .botId(cc.getBotId())
                .channel(cc.getChannel())
                .startedAt(cc.getStartedAt())
                .endedAt(cc.getEndedAt())
                .build();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private ContactResponse toResponse(Contact c) {
        return ContactResponse.builder()
            .id(c.getId())
            .userId(c.getUserId())
            .botId(c.getBotId())
            .displayName(c.getDisplayName())
            .email(c.getEmail())
            .phone(c.getPhone())
            .metadata(c.getMetadata())
            .createdAt(c.getCreatedAt())
            .updatedAt(c.getUpdatedAt())
            .build();
    }
}
