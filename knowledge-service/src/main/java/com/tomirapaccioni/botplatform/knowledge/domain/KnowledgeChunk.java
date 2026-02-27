package com.tomirapaccioni.botplatform.knowledge.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "knowledge_chunks", indexes = {
    @Index(name = "idx_knowledge_bot_id", columnList = "bot_id")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeChunk {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bot_id", nullable = false, length = 100)
    private String botId;

    @Column(name = "content", nullable = false, length = 4000)
    private String content;

    /**
     * Embedding almacenado como comma-separated floats (portable H2/PostgreSQL).
     * Para pgvector nativo se podría migrar a tipo vector.
     */
    @Column(name = "embedding", nullable = false, length = 16000)
    private String embedding;
}
