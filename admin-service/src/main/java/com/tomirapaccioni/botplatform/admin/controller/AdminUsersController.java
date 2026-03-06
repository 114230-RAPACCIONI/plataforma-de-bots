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
@Tag(name = "Admin Users", description = "Listado y detalle de usuarios (solo super admin)")
public class AdminUsersController {

    private final IdentityAdminClient identityAdminClient;

    @GetMapping("/users")
    @Operation(summary = "Listar usuarios (paginado)")
    public ResponseEntity<?> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String status) {
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.listUsers(page, size, email, status);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Detalle de usuario")
    public ResponseEntity<?> getUserDetail(@PathVariable Long userId) {
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.getUserDetail(userId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }

    @PatchMapping("/users/{userId}/status")
    @Operation(summary = "Cambiar estado del usuario (ACTIVE, SUSPENDED, INACTIVE)")
    public ResponseEntity<?> setUserStatus(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        Long adminUserId = parseLong(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required"));
        }
        String status = body != null ? body.get("status") : null;
        if (status == null || status.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "body.status required"));
        }
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.setUserStatus(userId, status, adminUserId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }

    @PostMapping("/users/{userId}/verify-email")
    @Operation(summary = "Verificar email del usuario (admin)")
    public ResponseEntity<?> verifyEmail(
            @PathVariable Long userId,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        Long adminUserId = parseLong(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required"));
        }
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.verifyEmailByAdmin(userId, adminUserId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }

    @PostMapping("/users/{userId}/reset-password")
    @Operation(summary = "Establecer nueva contraseña (admin)")
    public ResponseEntity<?> setPasswordByAdmin(
            @PathVariable Long userId,
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        Long adminUserId = parseLong(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required"));
        }
        String newPassword = body != null ? body.get("newPassword") : null;
        if (newPassword == null || newPassword.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "body.newPassword required"));
        }
        try {
            ResponseEntity<Map<String, Object>> resp = identityAdminClient.setPasswordByAdmin(userId, newPassword, adminUserId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "identity-service unreachable: " + e.getMessage()));
        }
    }

    private static Long parseLong(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
