package com.tomirapaccioni.botplatform.channel.controller;

import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import com.tomirapaccioni.botplatform.channel.infrastructure.persistence.ChannelConnectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * CRUD de conexiones de canal. En Fase 1 sin JWT; en producción requerirá autenticación.
 */
@RestController
@RequestMapping("/api/channels/connections")
@RequiredArgsConstructor
public class ChannelConnectionController {

    private final ChannelConnectionRepository connectionRepository;

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody CreateConnectionRequest request) {
        if (request.botId() == null || request.userId() == null || request.channelType() == null
                || request.credentials() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "botId, userId, channelType, credentials requeridos"));
        }
        ChannelConnection conn = ChannelConnection.builder()
                .botId(request.botId())
                .userId(request.userId())
                .channelType(request.channelType())
                .credentials(request.credentials())
                .status("CONNECTED")
                .build();
        conn = connectionRepository.save(conn);
        return ResponseEntity.ok(Map.of("id", conn.getId(), "botId", conn.getBotId(), "channelType", conn.getChannelType()));
    }

    public record CreateConnectionRequest(String botId, Long userId, String channelType, String credentials) {}
}
