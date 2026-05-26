package com.tomirapaccioni.botplatform.crm.controller;

import com.tomirapaccioni.botplatform.crm.application.dto.ContactConversationResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.CreateLeadRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.LeadResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.UpdateContactRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.UpdateLeadRequest;
import com.tomirapaccioni.botplatform.crm.application.service.ContactApplicationService;
import com.tomirapaccioni.botplatform.crm.application.service.LeadApplicationService;
import com.tomirapaccioni.botplatform.crm.infrastructure.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * APIs públicas CRM: listado y detalle de contactos, conversaciones y leads.
 * Requiere JWT (usuario autenticado); los datos se filtran por userId del token.
 */
@RestController
@RequestMapping("/api/crm")
@RequiredArgsConstructor
public class CrmController {

    private final ContactApplicationService contactApplicationService;
    private final LeadApplicationService leadApplicationService;

    @GetMapping("/contacts")
    public ResponseEntity<?> listContacts(
            @RequestParam(required = false) String botId,
            @RequestParam(required = false) String channel,
            @PageableDefault(size = 20) Pageable pageable) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        Page<ContactResponse> page = contactApplicationService.listContactsForUser(userId, pageable, botId, channel);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/contacts/{id}")
    public ResponseEntity<?> getContact(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        return contactApplicationService.getContactByIdForUser(id, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/contacts/{id}")
    public ResponseEntity<?> updateContact(@PathVariable Long id, @RequestBody(required = false) UpdateContactRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        if (request == null) request = new UpdateContactRequest();
        return contactApplicationService.updateContact(id, userId, request)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/contacts/{id}/conversations")
    public ResponseEntity<?> listContactConversations(
            @PathVariable Long id,
            @PageableDefault(size = 20) Pageable pageable) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        Page<ContactConversationResponse> page = contactApplicationService.listConversationsForContact(id, userId, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/leads")
    public ResponseEntity<?> listLeads(@PageableDefault(size = 20) Pageable pageable) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        Page<LeadResponse> page = leadApplicationService.listLeadsForUser(userId, pageable);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/leads/{id}")
    public ResponseEntity<?> getLead(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        return leadApplicationService.getLeadByIdForUser(id, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/leads/{id}")
    public ResponseEntity<?> updateLead(@PathVariable Long id, @RequestBody(required = false) UpdateLeadRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        if (request == null) request = new UpdateLeadRequest();
        return leadApplicationService.updateLead(id, userId, request)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/contacts/{contactId}/leads")
    public ResponseEntity<?> createLeadFromContact(
            @PathVariable Long contactId,
            @RequestBody(required = false) @Valid CreateLeadRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        try {
            LeadResponse created = leadApplicationService.createLeadFromContact(contactId, userId, request != null ? request : new CreateLeadRequest());
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
