package com.tomirapaccioni.botplatform.admin.controller;

import com.tomirapaccioni.botplatform.admin.client.IdentityAdminClient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin Organizations", description = "Listado y detalle de organizaciones (solo super admin)")
public class AdminOrganizationsController {

    private final IdentityAdminClient identityAdminClient;

    @GetMapping("/organizations")
    @Operation(summary = "Listar organizaciones (paginado)")
    public ResponseEntity<?> listOrganizations(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.listOrganizations(page, size);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }

    @GetMapping("/organizations/{organizationId}")
    @Operation(summary = "Detalle de organización")
    public ResponseEntity<?> getOrganizationDetail(@PathVariable Long organizationId) {
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.getOrganizationDetail(organizationId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }
}
