package com.tomirapaccioni.botplatform.analytics.controller;

import com.tomirapaccioni.botplatform.analytics.application.dto.AnalyticsUsageDTO;
import com.tomirapaccioni.botplatform.analytics.application.dto.BotAnalyticsDTO;
import com.tomirapaccioni.botplatform.analytics.application.dto.ConversationSummaryDTO;
import com.tomirapaccioni.botplatform.analytics.application.service.AnalyticsApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
@Tag(name = "Analytics", description = "Métricas y uso para el dashboard")
public class AnalyticsController {

    private final AnalyticsApplicationService analyticsService;

    @GetMapping("/usage")
    @Operation(summary = "Uso del mes actual", description = "Métricas de uso del usuario autenticado")
    public ResponseEntity<?> getCurrentUsage(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        try {
            AnalyticsUsageDTO dto = analyticsService.getCurrentUserUsage(authorization);
            return ResponseEntity.ok(dto);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", e.getMessage() != null ? e.getMessage() : "No autorizado"));
        }
    }

    @GetMapping("/bot/{botId}")
    @Operation(summary = "Analytics de un bot")
    public ResponseEntity<?> getBotAnalytics(
            @PathVariable String botId,
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        try {
            BotAnalyticsDTO dto = analyticsService.getBotAnalytics(botId, authorization);
            return ResponseEntity.ok(dto);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", e.getMessage() != null ? e.getMessage() : "No autorizado"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage() != null ? e.getMessage() : "Bot no encontrado"));
        }
    }

    @GetMapping("/conversations/{sessionId}/messages")
    @Operation(summary = "Mensajes de una conversación (inbox)")
    public ResponseEntity<?> getConversationMessages(@PathVariable String sessionId,
                                                     @RequestHeader(value = "Authorization", required = false) String authorization) {
        try {
            var list = analyticsService.getConversationMessages(sessionId, authorization);
            return ResponseEntity.ok(list);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", e.getMessage() != null ? e.getMessage() : "No autorizado"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage() != null ? e.getMessage() : "sessionId requerido"));
        }
    }

    @GetMapping("/conversations")
    @Operation(summary = "Conversaciones recientes del usuario")
    public ResponseEntity<?> getConversations(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        try {
            List<ConversationSummaryDTO> list = analyticsService.getConversationSummaries(authorization);
            return ResponseEntity.ok(list);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "UNAUTHORIZED", "message", e.getMessage() != null ? e.getMessage() : "No autorizado"));
        }
    }
}
