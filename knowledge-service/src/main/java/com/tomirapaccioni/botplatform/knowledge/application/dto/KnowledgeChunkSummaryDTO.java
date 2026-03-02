package com.tomirapaccioni.botplatform.knowledge.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Resumen de un chunk para listado (sin embedding).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeChunkSummaryDTO {
    private Long id;
    private String preview;
}
