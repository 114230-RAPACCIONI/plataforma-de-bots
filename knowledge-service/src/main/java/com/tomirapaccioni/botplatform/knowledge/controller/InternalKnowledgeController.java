package com.tomirapaccioni.botplatform.knowledge.controller;

import com.tomirapaccioni.botplatform.knowledge.application.service.KnowledgeApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Llamado por bot-runtime para RAG: búsqueda semántica por bot y query.
 */
@RestController
@RequestMapping("/api/internal/knowledge/bots")
@RequiredArgsConstructor
public class InternalKnowledgeController {

    private final KnowledgeApplicationService knowledgeService;

    @Value("${app.internal.key:}")
    private String internalKey;

    @GetMapping("/{botId}/search")
    public ResponseEntity<?> search(
            @PathVariable String botId,
            @RequestParam String query,
            @RequestParam(defaultValue = "5") int topK,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!isValidKey(key)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid or missing X-Internal-Key"));
        }
        int safeTopK = Math.min(Math.max(1, topK), 20);
        List<String> chunks = knowledgeService.search(botId, query, safeTopK);
        return ResponseEntity.ok(Map.of("chunks", chunks));
    }

    private boolean isValidKey(String key) {
        if (internalKey == null || internalKey.isBlank()) return true;
        return key != null && key.equals(internalKey);
    }
}
