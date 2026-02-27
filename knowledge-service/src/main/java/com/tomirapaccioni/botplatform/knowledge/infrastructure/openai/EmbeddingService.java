package com.tomirapaccioni.botplatform.knowledge.infrastructure.openai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmbeddingService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.openai.api-key:}")
    private String apiKey;

    @Value("${app.openai.embeddings-url:https://api.openai.com/v1/embeddings}")
    private String embeddingsUrl;

    @Value("${app.openai.embedding-model:text-embedding-3-small}")
    private String embeddingModel;

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Genera embedding para un texto. Retorna null si no está configurado o falla.
     */
    public float[] embed(String text) {
        if (!isConfigured() || text == null || text.isBlank()) return null;
        try {
            Map<String, Object> body = Map.of(
                    "model", embeddingModel,
                    "input", text.trim()
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey);
            ResponseEntity<String> response = restTemplate.exchange(
                    embeddingsUrl,
                    HttpMethod.POST,
                    new HttpEntity<>(body, headers),
                    String.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null)
                return null;
            JsonNode root = objectMapper.readTree(response.getBody());
            JsonNode data = root.get("data");
            if (data == null || !data.isArray() || data.isEmpty()) return null;
            JsonNode embedding = data.get(0).get("embedding");
            if (embedding == null || !embedding.isArray()) return null;
            float[] vec = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                vec[i] = (float) embedding.get(i).asDouble();
            }
            return vec;
        } catch (Exception e) {
            log.warn("Embedding failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Convierte float[] a string comma-separated para persistir.
     */
    public static String embeddingToString(float[] vec) {
        if (vec == null) return "";
        return IntStream.range(0, vec.length)
                .mapToObj(i -> String.valueOf(vec[i]))
                .collect(Collectors.joining(","));
    }

    /**
     * Parsea string comma-separated a float[].
     */
    public static float[] stringToEmbedding(String s) {
        if (s == null || s.isBlank()) return new float[0];
        String[] parts = s.split(",");
        float[] vec = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vec[i] = Float.parseFloat(parts[i].trim());
        }
        return vec;
    }

    /**
     * Cosine similarity entre dos vectores (ambos misma dimensión).
     */
    public static double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return 0.0;
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
