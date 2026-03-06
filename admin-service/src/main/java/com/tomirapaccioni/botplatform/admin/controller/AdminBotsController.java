package com.tomirapaccioni.botplatform.admin.controller;

import com.tomirapaccioni.botplatform.admin.client.BotCatalogAdminClient;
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
@Tag(name = "Admin Bots", description = "Listado y detalle de bots (solo super admin)")
public class AdminBotsController {

    private final BotCatalogAdminClient botCatalogAdminClient;

    @GetMapping("/bots")
    @Operation(summary = "Listar bots (paginado)")
    public ResponseEntity<?> listBots(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Boolean active) {
        try {
            ResponseEntity<Map<String, Object>> resp = botCatalogAdminClient.listBots(page, size, userId, organizationId, active);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "bot-catalog-service unreachable: " + e.getMessage()));
        }
    }

    @GetMapping("/bots/{botId}")
    @Operation(summary = "Detalle de bot")
    public ResponseEntity<?> getBotDetail(@PathVariable String botId) {
        try {
            ResponseEntity<Map<String, Object>> resp = botCatalogAdminClient.getBotDetail(botId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "bot-catalog-service unreachable: " + e.getMessage()));
        }
    }

    @PatchMapping("/bots/{botId}/active")
    @Operation(summary = "Activar o desactivar bot (admin)")
    public ResponseEntity<?> setBotActive(
            @PathVariable String botId,
            @RequestBody Map<String, Boolean> body,
            @RequestHeader(value = "X-Admin-User-Id", required = false) String adminUserIdHeader) {
        Long adminUserId = parseLong(adminUserIdHeader);
        if (adminUserId == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "X-Admin-User-Id required"));
        }
        Boolean active = body != null ? body.get("active") : null;
        if (active == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "body.active required"));
        }
        try {
            ResponseEntity<Map<String, Object>> resp = botCatalogAdminClient.setBotActiveByAdmin(botId, active, adminUserId);
            return ResponseEntity.status(resp.getStatusCode()).body(resp.getBody());
        } catch (HttpClientErrorException.NotFound e) {
            return ResponseEntity.notFound().build();
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (RestClientException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("error", "bot-catalog-service unreachable: " + e.getMessage()));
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
