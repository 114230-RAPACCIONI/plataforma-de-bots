package com.tomirapaccioni.botplatform.crm.controller;

import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.LinkConversationRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.ResolveContactRequest;
import com.tomirapaccioni.botplatform.crm.application.service.ContactApplicationService;
import com.tomirapaccioni.botplatform.crm.config.InternalKeyValidator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * APIs internas para bot-runtime y otros servicios: resolución de contacto y enlace de conversación.
 * Protegidas con X-Internal-Key.
 */
@Slf4j
@RestController
@RequestMapping("/api/internal/crm")
@RequiredArgsConstructor
public class InternalController {

    private final ContactApplicationService contactApplicationService;
    private final InternalKeyValidator internalKeyValidator;

    @PostMapping("/contacts/resolve")
    public ResponseEntity<?> resolveContact(
            @RequestBody @Valid ResolveContactRequest request,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        try {
            ContactResponse contact = contactApplicationService.getOrCreateContact(request);
            return ResponseEntity.ok(contact);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/contacts/{contactId}/conversations")
    public ResponseEntity<?> linkConversation(
            @PathVariable Long contactId,
            @RequestBody @Valid LinkConversationRequest body,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!internalKeyValidator.isValid(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        if (!body.getContactId().equals(contactId)) {
            return ResponseEntity.badRequest().body(Map.of("error", "contactId in path and body must match"));
        }
        try {
            contactApplicationService.linkConversation(body);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
