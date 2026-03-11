package com.tomirapaccioni.botplatform.crm.controller;

import com.tomirapaccioni.botplatform.crm.application.dto.CustomFieldDefinitionRequest;
import com.tomirapaccioni.botplatform.crm.application.dto.CustomFieldDefinitionResponse;
import com.tomirapaccioni.botplatform.crm.application.service.CustomFieldDefinitionService;
import com.tomirapaccioni.botplatform.crm.domain.CustomFieldScope;
import com.tomirapaccioni.botplatform.crm.infrastructure.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * API para definiciones de campos personalizados (CRM).
 * La UI usa estas definiciones para construir formularios dinámicos; los valores se guardan en metadata de Contact/Lead.
 */
@RestController
@RequestMapping("/api/crm/custom-fields")
@RequiredArgsConstructor
public class CustomFieldDefinitionController {

    private final CustomFieldDefinitionService customFieldDefinitionService;

    @GetMapping
    public ResponseEntity<?> list(
            @RequestParam(required = false) CustomFieldScope scope) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        List<CustomFieldDefinitionResponse> list = scope != null
                ? customFieldDefinitionService.listByUserAndScope(userId, scope)
                : customFieldDefinitionService.listAllForUser(userId);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        return customFieldDefinitionService.getByIdForUser(id, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<?> create(@Valid @RequestBody CustomFieldDefinitionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        try {
            CustomFieldDefinitionResponse created = customFieldDefinitionService.create(userId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PatchMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody CustomFieldDefinitionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "No autorizado"));
        }
        if (request == null) request = new CustomFieldDefinitionRequest();
        return customFieldDefinitionService.update(id, userId, request)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return customFieldDefinitionService.delete(id, userId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
