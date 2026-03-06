package com.tomirapaccioni.botplatform.runtime.controller;

import com.tomirapaccioni.botplatform.runtime.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.runtime.application.port.SecurityContextProvider;
import com.tomirapaccioni.botplatform.runtime.application.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
