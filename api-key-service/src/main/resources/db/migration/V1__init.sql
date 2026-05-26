-- =====================================================================
-- api-key-service - schema inicial
-- Tabla: api_keys
-- Diseñado para PostgreSQL 14+.
-- =====================================================================

CREATE TABLE api_keys (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    organization_id BIGINT,
    bot_id          VARCHAR(100),
    key_prefix      VARCHAR(16),
    key_hash        VARCHAR(255) NOT NULL,
    name            VARCHAR(200) NOT NULL,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    last_used_at    TIMESTAMP,
    expires_at      TIMESTAMP,
    created_at      TIMESTAMP    NOT NULL,
    updated_at      TIMESTAMP,
    CONSTRAINT uk_apikey_key_hash UNIQUE (key_hash)
);

CREATE INDEX idx_apikey_user_id    ON api_keys (user_id);
CREATE INDEX idx_apikey_key_prefix ON api_keys (key_prefix);
-- key_hash unique ya creado vía constraint anterior; no necesita index adicional.
