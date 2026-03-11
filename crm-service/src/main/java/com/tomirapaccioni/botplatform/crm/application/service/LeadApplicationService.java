package com.tomirapaccioni.botplatform.crm.application.service;

import com.tomirapaccioni.botplatform.crm.application.dto.CreateLeadRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.LeadResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.UpdateLeadRequest;
import com.tomirapaccioni.botplatform.crm.domain.Contact;
import com.tomirapaccioni.botplatform.crm.domain.Lead;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.ContactRepository;
import com.tomirapaccioni.botplatform.crm.infrastructure.persistence.LeadRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class LeadApplicationService {

    private final LeadRepository leadRepository;
    private final ContactRepository contactRepository;

    @Transactional
    public LeadResponse createLeadFromContact(Long contactId, Long userId, CreateLeadRequest request) {
        Contact contact = contactRepository.findById(contactId)
                .filter(c -> userId.equals(c.getUserId()))
                .orElseThrow(() -> new IllegalArgumentException("Contacto no encontrado o no pertenece al usuario"));
        Lead lead = Lead.builder()
                .contact(contact)
                .stage(request != null && request.getStage() != null ? request.getStage() : "new")
                .source(request != null ? request.getSource() : null)
                .assignedTo(request != null ? request.getAssignedTo() : null)
                .score(request != null ? request.getScore() : null)
                .metadata(request != null ? request.getMetadata() : null)
                .build();
        lead = leadRepository.save(lead);
        return toResponse(lead);
    }

    public Page<LeadResponse> listLeadsForUser(Long userId, Pageable pageable) {
        if (userId == null) throw new IllegalArgumentException("userId es obligatorio");
        return leadRepository.findByContactUserIdOrderByUpdatedAtDesc(userId, pageable)
                .map(this::toResponse);
    }

    public Optional<LeadResponse> getLeadByIdForUser(Long leadId, Long userId) {
        if (userId == null) return Optional.empty();
        return leadRepository.findByIdAndContactUserId(leadId, userId).map(this::toResponse);
    }

    @Transactional
    public Optional<LeadResponse> updateLead(Long leadId, Long userId, UpdateLeadRequest request) {
        if (userId == null || request == null) return Optional.empty();
        return leadRepository.findByIdAndContactUserId(leadId, userId)
                .map(lead -> {
                    if (request.getStage() != null) lead.setStage(request.getStage());
                    if (request.getAssignedTo() != null) lead.setAssignedTo(request.getAssignedTo());
                    if (request.getMetadata() != null) lead.setMetadata(request.getMetadata());
                    return leadRepository.save(lead);
                })
                .map(this::toResponse);
    }

    private LeadResponse toResponse(Lead l) {
        return LeadResponse.builder()
                .id(l.getId())
                .contactId(l.getContact().getId())
                .stage(l.getStage())
                .source(l.getSource())
                .assignedTo(l.getAssignedTo())
                .score(l.getScore())
                .metadata(l.getMetadata())
                .createdAt(l.getCreatedAt())
                .updatedAt(l.getUpdatedAt())
                .build();
    }
}
