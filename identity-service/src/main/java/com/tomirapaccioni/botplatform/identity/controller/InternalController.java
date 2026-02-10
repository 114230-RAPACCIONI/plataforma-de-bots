package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Endpoints internos para otros microservicios (subscription-service, etc.).
 * Validan X-Internal-Key.
 */
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
@Tag(name = "Interno", description = "Llamadas desde otros servicios")
public class InternalController {

    private final UserService userService;

    @Value("${app.internal.key:}")
    private String internalKey;

    @GetMapping("/users/{userId}")
    @Operation(summary = "Obtener usuario por ID (email, name para notificaciones)")
    public ResponseEntity<?> getUserById(
            @PathVariable Long userId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidInternalKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        return userService.findById(userId)
                .map(user -> ResponseEntity.ok(Map.of(
                        "id", user.getId(),
                        "email", user.getEmail() != null ? user.getEmail() : "",
                        "name", user.getName() != null ? user.getName() : ""
                )))
                .orElse(ResponseEntity.notFound().build());
    }

    private boolean isValidInternalKey(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
