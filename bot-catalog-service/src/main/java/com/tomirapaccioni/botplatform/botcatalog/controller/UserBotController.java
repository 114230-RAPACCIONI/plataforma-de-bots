package com.tomirapaccioni.botplatform.botcatalog.controller;

import com.tomirapaccioni.botplatform.botcatalog.application.dto.CreateBotDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.dto.UpdateBotDTO;
import com.tomirapaccioni.botplatform.botcatalog.application.service.BotCatalogApplicationService;
import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.security.SecurityUtils;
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

    @GetMapping
    @Operation(summary = "Listar bots del usuario")
    public ResponseEntity<List<Bot>> getMyBots() {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return ResponseEntity.ok(botCatalogService.getBotsByUserId(userId));
    }

    @GetMapping("/{botId}")
    @Operation(summary = "Obtener bot por ID")
    public ResponseEntity<Bot> getMyBot(@PathVariable String botId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return botCatalogService.getBotByIdAndUserId(botId, userId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @Operation(summary = "Crear bot")
    public ResponseEntity<?> createMyBot(@Valid @RequestBody CreateBotDTO dto) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            Bot created = botCatalogService.createBotForUser(
                    userId, dto.getId(), dto.getName(), dto.getType(),
                    dto.getDescription(), dto.getActive(), dto.getConfig());
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al crear bot: " + e.getMessage()));
        }
    }

    @PutMapping("/{botId}")
    @Operation(summary = "Actualizar bot")
    public ResponseEntity<?> updateMyBot(@PathVariable String botId, @Valid @RequestBody UpdateBotDTO dto) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            return botCatalogService.updateBotForUser(botId, userId, dto.getName(), dto.getType(),
                            dto.getDescription(), dto.getActive(), dto.getConfig())
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Error al actualizar bot: " + e.getMessage()));
        }
    }

    @DeleteMapping("/{botId}")
    @Operation(summary = "Eliminar bot")
    public ResponseEntity<Map<String, String>> deleteMyBot(@PathVariable String botId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        boolean deleted = botCatalogService.deleteBotForUser(botId, userId);
        if (deleted) return ResponseEntity.ok(Map.of("message", "Bot eliminado exitosamente"));
        return ResponseEntity.notFound().build();
    }

    @PatchMapping("/{botId}/active")
    @Operation(summary = "Activar o desactivar bot")
    public ResponseEntity<?> setMyBotActive(@PathVariable String botId, @RequestBody Map<String, Boolean> body) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        Boolean active = body != null ? body.get("active") : null;
        if (active == null) return ResponseEntity.badRequest().body(Map.of("error", "El campo active es requerido"));
        return botCatalogService.setBotActiveForUser(botId, userId, active)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
