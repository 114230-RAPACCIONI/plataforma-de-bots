package com.tomirapaccioni.botplatform.identity.controller;

import com.tomirapaccioni.botplatform.identity.application.service.GdprService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoints GDPR (BLOQUE 9).
 *
 * <p>Cubre los derechos minimos para operar en la UE:
 * <ul>
 *   <li>{@code GET /api/v1/me/gdpr/export} - exportar datos personales (Art. 15).</li>
 *   <li>{@code DELETE /api/v1/me} - derecho al olvido (Art. 17, soft-delete con anonimizacion).</li>
 * </ul>
 *
 * <p>Ambos endpoints requieren Bearer token (usuario autenticado).
 * El usuario solo puede operar sobre su propia cuenta.
 */
@Slf4j
@RestController
@RequestMapping({"/api/me", "/api/v1/me"})
@RequiredArgsConstructor
@Tag(name = "GDPR", description = "Derechos del titular de los datos (export, delete)")
public class GdprController {

    private final GdprService gdprService;

    @GetMapping(value = "/gdpr/export", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Exporta los datos personales del usuario autenticado (GDPR Art. 15)")
    public ResponseEntity<?> export(Authentication authentication) {
        Long userId = extractUserId(authentication);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Map<String, Object> data = gdprService.exportPersonalData(userId);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"user-data-" + userId + ".json\"")
                .body(data);
    }

    @DeleteMapping
    @Operation(summary = "Elimina la cuenta del usuario autenticado (GDPR Art. 17, anonimizacion soft-delete)")
    public ResponseEntity<Map<String, Object>> deleteAccount(Authentication authentication) {
        Long userId = extractUserId(authentication);
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        gdprService.deleteAccount(userId);
        log.info("GDPR delete completado para userId={}", userId);
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Cuenta anonimizada. Sesion invalidada.",
                "userId", userId
        ));
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long)) {
            return null;
        }
        return (Long) authentication.getPrincipal();
    }
}
