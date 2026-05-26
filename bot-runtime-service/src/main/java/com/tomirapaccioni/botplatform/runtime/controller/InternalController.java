package com.tomirapaccioni.botplatform.runtime.controller;

import com.tomirapaccioni.botplatform.events.EventPayloadKeys;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.runtime.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.runtime.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import com.tomirapaccioni.botplatform.runtime.application.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.tomirapaccioni.botplatform.runtime.application.dto.MessageDTO;

/**
 * Endpoints internos (X-Internal-Key + X-User-Id) para analytics-service.
 */
@Slf4j
@RestController
@RequestMapping("/api/internal")
@RequiredArgsConstructor
@Tag(name = "Interno", description = "Llamadas desde analytics-service")
public class InternalController {

    private final MessageService messageService;
    private final SecurityContextProvider securityContextProvider;
    private final PlatformEventPublisher platformEventPublisher;

    @GetMapping("/conversations")
    @Operation(summary = "Resúmenes de conversaciones del usuario")
    public ResponseEntity<?> getConversations() {
        Long userId = securityContextProvider.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", "X-User-Id required"));
        }
        List<ConversationSummaryDTO> list = messageService.getConversationSummariesByUserId(String.valueOf(userId));
        return ResponseEntity.ok(list);
    }

    @GetMapping("/conversations/{sessionId}/messages")
    @Operation(summary = "Mensajes de una conversación (inbox)")
    public ResponseEntity<?> getConversationMessages(@PathVariable String sessionId) {
        Long userId = securityContextProvider.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", "X-User-Id required"));
        }
        List<MessageDTO> messages = messageService.getMessagesForSessionAndUser(sessionId, String.valueOf(userId));
        return ResponseEntity.ok(messages);
    }

    /**
     * BLOQUE 8 - Inbox responder.
     * Permite al operador humano enviar una respuesta manual a una conversacion.
     * - Persiste el mensaje con rol AGENT.
     * - Reabre la conversacion si estaba cerrada por inactividad.
     * - Publica message.responded con flag agentReply=true para que
     *   webhook-service notifique a integradores externos (Meta/Telegram).
     */
    @PostMapping("/conversations/{sessionId}/operator-reply")
    @Operation(summary = "Responder mensaje desde el inbox como operador humano")
    public ResponseEntity<?> operatorReply(@PathVariable String sessionId,
                                           @Valid @RequestBody OperatorReplyRequest body) {
        Long userId = securityContextProvider.getCurrentUserId();
        if (userId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", "X-User-Id required"));
        }
        try {
            MessageDTO created = messageService.appendOperatorReply(sessionId, String.valueOf(userId),
                    body.getAgentName(), body.getContent());
            publishAgentReplyEvent(userId, sessionId, created, body.getAgentName());
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "BAD_REQUEST", "message", e.getMessage()));
        }
    }

    private void publishAgentReplyEvent(Long userId, String sessionId, MessageDTO msg, String agentName) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put(EventPayloadKeys.SESSION_ID, sessionId);
            payload.put(EventPayloadKeys.CONTENT, msg.getContent());
            payload.put("agentReply", true);
            payload.put("agentName", agentName != null ? agentName : "operator");
            payload.put("messageId", msg.getId());
            payload.put("timestamp", msg.getTimestamp() != null ? msg.getTimestamp().toString() : null);
            platformEventPublisher.publish(EventType.MESSAGE_RESPONDED, userId, payload);
        } catch (Exception e) {
            log.warn("Fallo publicando message.responded (agentReply): {}", e.getMessage());
        }
    }

    @Data
    public static class OperatorReplyRequest {
        @NotBlank
        private String content;
        private String agentName;
    }
}
