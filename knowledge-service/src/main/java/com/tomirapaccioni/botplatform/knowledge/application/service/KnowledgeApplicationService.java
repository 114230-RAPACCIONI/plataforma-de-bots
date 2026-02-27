package com.tomirapaccioni.botplatform.knowledge.application.service;

import com.tomirapaccioni.botplatform.knowledge.domain.KnowledgeChunk;
import com.tomirapaccioni.botplatform.knowledge.infrastructure.openai.EmbeddingService;
import com.tomirapaccioni.botplatform.knowledge.infrastructure.persistence.KnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

record ScoredChunk(String content, double score) {}

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeApplicationService {

    private final KnowledgeChunkRepository repository;
    private final EmbeddingService embeddingService;
    private final ChunkingService chunkingService;

    @Transactional
    public boolean hasEmbeddingConfig() {
        return embeddingService.isConfigured();
    }

    @Transactional
    public int addKnowledge(String botId, String text) {
        if (botId == null || botId.isBlank() || text == null || text.isBlank()) return 0;
        if (!embeddingService.isConfigured()) {
            log.warn("OpenAI embeddings no configurado; no se puede guardar conocimiento.");
            return 0;
        }
        List<String> chunks = chunkingService.chunk(text);
        int saved = 0;
        for (String content : chunks) {
            float[] embedding = embeddingService.embed(content);
            if (embedding == null) continue;
            KnowledgeChunk chunk = KnowledgeChunk.builder()
                    .botId(botId)
                    .content(content)
                    .embedding(EmbeddingService.embeddingToString(embedding))
                    .build();
            repository.save(chunk);
            saved++;
        }
        log.info("Knowledge added for bot={}: {} chunks", botId, saved);
        return saved;
    }

    /**
     * Búsqueda semántica: embed del query y similitud coseno con chunks del bot. Retorna top-k contenidos.
     */
    public List<String> search(String botId, String query, int topK) {
        if (botId == null || botId.isBlank() || query == null || query.isBlank() || topK <= 0)
            return List.of();
        if (!embeddingService.isConfigured()) return List.of();
        float[] queryEmbedding = embeddingService.embed(query);
        if (queryEmbedding == null) return List.of();
        List<KnowledgeChunk> chunks = repository.findByBotIdOrderByIdAsc(botId);
        if (chunks.isEmpty()) return List.of();
        List<ScoredChunk> scored = chunks.stream()
                .map(c -> new ScoredChunk(c.getContent(),
                        EmbeddingService.cosineSimilarity(queryEmbedding,
                                EmbeddingService.stringToEmbedding(c.getEmbedding()))))
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(topK)
                .toList();
        return scored.stream().map(ScoredChunk::content).toList();
    }
}
