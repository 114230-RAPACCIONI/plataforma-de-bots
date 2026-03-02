package com.tomirapaccioni.botplatform.botcatalog.controller;

import com.tomirapaccioni.botplatform.botcatalog.application.dto.BotVersionDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.dto.CreateBotDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.dto.UpdateBotDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.service.BotCatalogApplicationService;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.security.CurrentUserProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user/bots")
@RequiredArgsConstructor
@Tag(name = "User - Bots", description = "CRUD de bots del usuario")
public class UserBotController {

    private final BotCatalogApplicationService botCatalogService;
    private final CurrentUserProvider currentUserProvider;

    @GetMapping
    @Operation(summary = "Listar bots (personales o de organización según X-Organization-Id)")
    public ResponseEntity<List<Bot>> getMyBots(
            @RequestHeader(value = "X-Organization-Id", required = false) Long organizationId) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(botCatalogService.getBotsByUserId(userId, organizationId));
    }

    @GetMapping("/{botId}")
    @Operation(summary = "Obtener bot por ID")
    public ResponseEntity<Bot> getMyBot(@PathVariable String botId) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return botCatalogService.getBotByIdAndUserId(botId, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Crear bot")
    public ResponseEntity<?> createMyBot(@Valid @RequestBody CreateBotDTO dto) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Bot created = botCatalogService.createBotForUser(
                userId, dto.getId(), dto.getName(), dto.getType(),
                dto.getDescription(), dto.getActive(), dto.getConfig(), dto.getOrganizationId());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{botId}")
    @Operation(summary = "Actualizar bot")
    public ResponseEntity<?> updateMyBot(@PathVariable String botId, @Valid @RequestBody UpdateBotDTO dto) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return botCatalogService.updateBotForUser(botId, userId, dto.getName(), dto.getType(),
                        dto.getDescription(), dto.getActive(), dto.getConfig())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{botId}")
    @Operation(summary = "Eliminar bot")
    public ResponseEntity<Map<String, String>> deleteMyBot(@PathVariable String botId) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean deleted = botCatalogService.deleteBotForUser(botId, userId);
        if (deleted) return ResponseEntity.ok(Map.of("message", "Bot eliminado exitosamente"));
        return ResponseEntity.notFound().build();
    }

    @PatchMapping("/{botId}/active")
    @Operation(summary = "Activar o desactivar bot")
    public ResponseEntity<?> setMyBotActive(@PathVariable String botId, @RequestBody Map<String, Boolean> body) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Boolean active = body != null ? body.get("active") : null;
        if (active == null) return ResponseEntity.badRequest().body(Map.of("error", "El campo active es requerido"));
        return botCatalogService.setBotActiveForUser(botId, userId, active)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{botId}/versions/publish")
    @Operation(summary = "Publicar versión (el runtime usará esta versión)")
    public ResponseEntity<?> publishVersion(@PathVariable String botId) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return botCatalogService.publish(botId, userId)
                .map(v -> ResponseEntity.status(HttpStatus.CREATED).body(BotVersionDTO.from(v)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{botId}/versions")
    @Operation(summary = "Listar versiones del bot")
    public ResponseEntity<List<BotVersionDTO>> listVersions(@PathVariable String botId) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        List<BotVersionDTO> list = botCatalogService.listVersions(botId, userId).stream()
                .map(BotVersionDTO::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PutMapping("/{botId}/versions/published")
    @Operation(summary = "Rollback: establecer qué versión está publicada (versionId en body)")
    public ResponseEntity<?> setPublishedVersion(@PathVariable String botId, @RequestBody Map<String, Long> body) {
        Long userId = currentUserProvider.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Long versionId = body != null ? body.get("versionId") : null;
        if (versionId == null) return ResponseEntity.badRequest().body(Map.of("error", "versionId es requerido"));
        boolean ok = botCatalogService.setPublishedVersion(botId, versionId, userId);
        return ok ? ResponseEntity.ok(Map.of("message", "Versión publicada actualizada")) : ResponseEntity.notFound().build();
    }
}
