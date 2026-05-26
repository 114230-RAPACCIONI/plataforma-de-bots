-- =====================================================================
-- identity-service - V2: refresh_tokens persistidos (BLOQUE 6).
-- Permite refresh token rotation y revocacion (logout, logout-all,
-- cambio de password, reset password).
-- =====================================================================

CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    token_hash  VARCHAR(64)  NOT NULL,
    expires_at  TIMESTAMP    NOT NULL,
    revoked_at  TIMESTAMP,
    created_at  TIMESTAMP    NOT NULL,
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash)
);

CREATE UNIQUE INDEX idx_refresh_token_hash ON refresh_tokens (token_hash);
CREATE INDEX idx_refresh_user_id           ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_expires_at        ON refresh_tokens (expires_at);
