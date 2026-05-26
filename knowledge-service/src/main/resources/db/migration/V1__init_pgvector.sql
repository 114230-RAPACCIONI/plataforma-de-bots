-- =====================================================================
-- knowledge-service - V1 (BLOQUE 8).
-- Habilita pgvector y crea el schema base.
-- =====================================================================
-- Estrategia:
--   * Habilitar la extension vector (idempotente).
--   * Crear la tabla knowledge_chunks con la columna embedding (String) que
--     usa hoy el codigo, PLUS una columna embedding_vec (vector) lista para
--     migrar a busqueda nativa pgvector.
--   * Indice HNSW para busqueda por similitud coseno O(log n) en lugar
--     del O(n) actual en Java.
--
-- Compatibilidad: el codigo actual sigue funcionando con la columna
-- embedding (String csv). Cuando se active el flag
-- `app.knowledge.pgvector.enabled=true`, las nuevas inserciones tambien
-- llenan embedding_vec y las busquedas usan el operador `<=>`.
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS knowledge_chunks (
    id            BIGSERIAL PRIMARY KEY,
    bot_id        VARCHAR(100)  NOT NULL,
    content       VARCHAR(4000) NOT NULL,
    embedding     VARCHAR(16000) NOT NULL,
    -- Default dimension: text-embedding-3-small de OpenAI = 1536.
    -- Si cambias el modelo, ajustar aqui (requiere migracion adicional).
    embedding_vec vector(1536)
);

CREATE INDEX IF NOT EXISTS idx_knowledge_bot_id
    ON knowledge_chunks (bot_id);

-- Indice HNSW (Hierarchical Navigable Small World): mejor latencia para top-k.
-- m = conexiones por nodo (default 16). ef_construction = calidad/build cost (default 64).
-- Operator class vector_cosine_ops -> similitud coseno (1 - cos_sim).
CREATE INDEX IF NOT EXISTS idx_knowledge_embedding_hnsw
    ON knowledge_chunks
    USING hnsw (embedding_vec vector_cosine_ops);
