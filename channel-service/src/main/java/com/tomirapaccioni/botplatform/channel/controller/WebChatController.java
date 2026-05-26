package com.tomirapaccioni.botplatform.channel.controller;

import com.tomirapaccioni.botplatform.channel.application.dto.BotMessageRequest;
import com.tomirapaccioni.botplatform.channel.application.service.ChannelMessageProcessor;
import com.tomirapaccioni.botplatform.channel.domain.ChannelConnection;
import com.tomirapaccioni.botplatform.channel.infrastructure.persistence.ChannelConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Endpoint para widget de chat web embebido.
 * No usa webhook externo: el widget envía el mensaje y recibe la respuesta en la misma petición.
 * Ruta: POST /api/channels/web-chat/{connectionId}/message
 */
@Slf4j
@RestController
@RequestMapping("/api/channels/web-chat")
@RequiredArgsConstructor
public class WebChatController {

    private final ChannelConnectionRepository connectionRepository;
    private final ChannelMessageProcessor processor;

    @PostMapping("/{connectionId}/message")
    public ResponseEntity<Map<String, Object>> sendMessage(
            @PathVariable Long connectionId,
            @RequestBody WebChatMessageRequest body) {

        var connOpt = connectionRepository.findByIdAndStatus(connectionId, "CONNECTED");
        if (connOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        ChannelConnection conn = connOpt.get();
        if (!"web_chat".equalsIgnoreCase(conn.getChannelType())) {
            return ResponseEntity.badRequest().build();
        }

        if (body.message() == null || body.message().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "message requerido"));
        }

        String sessionId = body.sessionId() != null ? body.sessionId() : "web-" + connectionId;

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("channel", "web_chat");
        metadata.put("externalContactId", sessionId);

        BotMessageRequest request = BotMessageRequest.builder()
                .botId(conn.getBotId())
                .userId(String.valueOf(conn.getUserId()))
                .message(body.message())
                .sessionId(sessionId)
                .metadata(metadata)
                .build();

        var result = processor.process(request, conn);
        Map<String, Object> response = new HashMap<>();
        response.put("success", result.success());
        response.put("message", result.message());
        return ResponseEntity.ok(response);
    }

    public record WebChatMessageRequest(String message, String sessionId) {}
}
