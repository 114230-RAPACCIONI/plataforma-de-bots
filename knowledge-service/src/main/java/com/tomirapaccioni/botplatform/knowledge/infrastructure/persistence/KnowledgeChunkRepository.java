package com.tomirapaccioni.botplatform.knowledge.infrastructure.persistence;

import com.tomirapaccioni.botplatform.knowledge.domain.KnowledgeChunk;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeChunkRepository extends JpaRepository<KnowledgeChunk, Long> {

    List<KnowledgeChunk> findByBotIdOrderByIdAsc(String botId);
}
