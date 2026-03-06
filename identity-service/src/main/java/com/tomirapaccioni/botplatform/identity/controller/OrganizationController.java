package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.dto.*;
import com.tomirapaccioni.botplatform.identity.application.service.OrganizationService;
import com.tomirapaccioni.botplatform.identity.domain.Organization;
import com.tomirapaccioni.botplatform.identity.domain.OrganizationRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth/organizations")
@RequiredArgsConstructor
@Tag(name = "Organizaciones", description = "CRUD de organizaciones y miembros")
public class OrganizationController {

    private final OrganizationService organizationService;

    private Long currentUserId(Authentication auth) {
        if (auth == null || auth.getPrincipal() == null) return null;
        Object p = auth.getPrincipal();
        if (p instanceof Long) return (Long) p;
        return null;
    }

    @PostMapping
    @Operation(summary = "Crear organización")
    public ResponseEntity<?> create(@Valid @RequestBody CreateOrganizationRequestDTO request, Authentication auth) {
        Long userId = currentUserId(auth);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            Organization org = organizationService.create(userId, request.getName(), request.getSlug());
            return ResponseEntity.status(HttpStatus.CREATED).body(OrganizationDTO.from(org));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    @Operation(summary = "Listar mis organizaciones")
    public ResponseEntity<List<OrganizationDTO>> list(Authentication auth) {
        Long userId = currentUserId(auth);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<OrganizationDTO> list = organizationService.findByUserId(userId).stream()
                .map(OrganizationDTO::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de organización (requiere ser miembro VIEWER+)")
    public ResponseEntity<?> getById(@PathVariable Long id, Authentication auth) {
        Long userId = currentUserId(auth);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Optional<Organization> org = organizationService.findByIdAndMember(id, userId, OrganizationRole.VIEWER);
        return org.map(o -> ResponseEntity.ok(OrganizationDTO.from(o))).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "Listar miembros (requiere VIEWER+)")
    public ResponseEntity<?> getMembers(@PathVariable Long id, Authentication auth) {
        Long userId = currentUserId(auth);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (!organizationService.hasRoleAtLeast(id, userId, OrganizationRole.VIEWER))
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        List<OrganizationMemberDTO> dtos = organizationService.getMemberDTOs(id);
        return ResponseEntity.ok(dtos);
    }

    @PostMapping("/{id}/members")
    @Operation(summary = "Invitar miembro (email o userId + role). Requiere ADMIN+")
    public ResponseEntity<?> addMember(@PathVariable Long id, @Valid @RequestBody AddMemberRequestDTO request, Authentication auth) {
        Long userId = currentUserId(auth);
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            OrganizationMemberDTO dto = organizationService.addMemberAndReturnDTO(id, userId, request.getEmailOrUserId(), request.getRole());
            return ResponseEntity.status(HttpStatus.CREATED).body(dto);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}/members/{userId}")
    @Operation(summary = "Eliminar miembro. Requiere ADMIN+ (o el propio usuario para salir)")
    public ResponseEntity<?> removeMember(@PathVariable Long id, @PathVariable Long userId, Authentication auth) {
        Long currentUser = currentUserId(auth);
        if (currentUser == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            organizationService.removeMember(id, currentUser, userId);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
