package com.tomirapaccioni.botplatform.knowledge.application.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChunkingService {

    @Value("${app.knowledge.chunk-size:500}")
    private int chunkSize;

    @Value("${app.knowledge.chunk-overlap:50}")
    private int chunkOverlap;

    /**
     * Fragmenta el texto en chunks de tamaño fijo con solapamiento.
     */
    public List<String> chunk(String text) {
        if (text == null || text.isBlank()) return List.of();
        String normalized = text.trim().replaceAll("\\s+", " ");
        if (normalized.length() <= chunkSize) return List.of(normalized);
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + chunkSize, normalized.length());
            String chunk = normalized.substring(start, end).trim();
            if (!chunk.isEmpty()) chunks.add(chunk);
            start += chunkSize - chunkOverlap;
            if (start >= normalized.length()) break;
        }
        return chunks;
    }
}
