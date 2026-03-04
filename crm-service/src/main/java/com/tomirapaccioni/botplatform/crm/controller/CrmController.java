package com.tomirapaccioni.botplatform.crm.controller;

import com.tomirapaccioni.botplatform.crm.application.dto.ContactConversationResponse;
import com.tomirapaccioni.botplatform.crm.application.dto.ContactResponse;
import com.tomirapaccioni.botplatform.crm.application.service.ContactApplicationService;
import com.tomirapaccioni.botplatform.crm.infrastructure.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * APIs públicas CRM: listado y detalle de contactos y conversaciones.
 * Requiere JWT (usuario autenticado); los datos se filtran por userId del token.
 */
@RestController
@RequestMapping("/api/crm")
@RequiredArgsConstructor
public class CrmController {

    private final ContactApplicationService contactApplicationService;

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
}
