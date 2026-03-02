package com.tomirapaccioni.botplatform.knowledge.controller;

import com.tomirapaccioni.botplatform.knowledge.application.dto.AddKnowledgeRequestDTO;
import com.tomirapaccioni.botplatform.knowledge.application.dto.KnowledgeChunkSummaryDTO;
import com.tomirapaccioni.botplatform.knowledge.application.service.KnowledgeApplicationService;
import com.tomirapaccioni.botplatform.knowledge.infrastructure.integration.BotCatalogClient;
import com.tomirapaccioni.botplatform.knowledge.infrastructure.security.SecurityUtils;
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
@RequestMapping("/api/knowledge/bots")
@RequiredArgsConstructor
@Tag(name = "Conocimiento (RAG)", description = "Carga de texto para conocimiento del bot")
public class KnowledgeController {

    private final KnowledgeApplicationService knowledgeService;
    private final BotCatalogClient botCatalogClient;

    @PostMapping("/{botId}/chunks")
    @Operation(summary = "Añadir conocimiento", description = "Fragmenta el texto, genera embeddings y guarda chunks para el bot. Requiere ser dueño del bot.")
    public ResponseEntity<?> addKnowledge(
            @PathVariable String botId,
            @Valid @RequestBody AddKnowledgeRequestDTO request) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (!botCatalogClient.isBotOwnedByUser(botId, userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "No tienes acceso a este bot"));
        }
        if (!knowledgeService.hasEmbeddingConfig()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Servicio de embeddings no configurado (OPENAI_API_KEY)"));
        }
        int chunksSaved = knowledgeService.addKnowledge(botId, request.getText());
        return ResponseEntity.ok(Map.of("chunksSaved", chunksSaved, "botId", botId));
    }

    @GetMapping("/{botId}/chunks")
    @Operation(summary = "Listar chunks de conocimiento del bot (preview, sin embeddings)")
    public ResponseEntity<?> listChunks(@PathVariable String botId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (!botCatalogClient.isBotOwnedByUser(botId, userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "No tienes acceso a este bot"));
        }
        List<KnowledgeChunkSummaryDTO> list = knowledgeService.listChunks(botId);
        return ResponseEntity.ok(list);
    }

    @DeleteMapping("/{botId}/chunks/{chunkId}")
    @Operation(summary = "Eliminar un chunk de conocimiento")
    public ResponseEntity<?> deleteChunk(@PathVariable String botId, @PathVariable Long chunkId) {
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (!botCatalogClient.isBotOwnedByUser(botId, userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        boolean deleted = knowledgeService.deleteChunk(chunkId, botId);
        if (!deleted) return ResponseEntity.notFound().build();
        return ResponseEntity.noContent().build();
    }
}
