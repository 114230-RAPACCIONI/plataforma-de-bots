package com.tomirapaccioni.botplatform.channel.controller;

import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import com.tomirapaccioni.botplatform.channel.infrastructure.persistence.ChannelConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * CRUD de conexiones de canal. Requiere JWT autenticado (ver SecurityConfig).
 * El {@code userId} se extrae del JWT (principal), nunca del body, para evitar IDOR.
 */
@Slf4j
@RestController
@RequestMapping("/api/channels/connections")
@RequiredArgsConstructor
public class ChannelConnectionController {

    private final ChannelConnectionRepository connectionRepository;

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(
            Authentication authentication,
            @RequestBody CreateConnectionRequest request) {
        Long userId = extractUserId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Authentication required"));
        }
        if (request.botId() == null || request.channelType() == null || request.credentials() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "botId, channelType, credentials requeridos"));
        }
        ChannelConnection conn = ChannelConnection.builder()
                .botId(request.botId())
                .userId(userId)
                .channelType(request.channelType())
                .credentials(request.credentials())
                .status("CONNECTED")
                .build();
        conn = connectionRepository.save(conn);
        return ResponseEntity.ok(Map.of(
            "id", conn.getId(),
            "botId", conn.getBotId(),
            "channelType", conn.getChannelType(),
            "status", conn.getStatus()
        ));
    }

    @GetMapping
    public ResponseEntity<List<ChannelConnection>> list(Authentication authentication) {
        Long userId = extractUserId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(connectionRepository.findByUserId(userId));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long id) {
        Long userId = extractUserId(authentication);
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        var conn = connectionRepository.findById(id);
        if (conn.isEmpty()) return ResponseEntity.notFound().build();
        // Defense in depth: verificar que la conexion pertenece al usuario autenticado.
        if (!userId.equals(conn.get().getUserId())) {
            log.warn("DELETE /api/channels/connections/{} denied: user {} != owner {}",
                id, userId, conn.get().getUserId());
            return ResponseEntity.status(403).build();
        }
        connectionRepository.delete(conn.get());
        return ResponseEntity.noContent().build();
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication == null) return null;
        Object principal = authentication.getPrincipal();
        if (principal instanceof Long) return (Long) principal;
        if (principal instanceof Number) return ((Number) principal).longValue();
        try {
            return Long.parseLong(String.valueOf(principal));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public record CreateConnectionRequest(String botId, String channelType, String credentials) {}
}
