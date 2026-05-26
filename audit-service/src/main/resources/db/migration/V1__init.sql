-- =====================================================================
-- audit-service - schema inicial
-- Tabla: audit_events (append-only)
-- =====================================================================

CREATE TABLE audit_events (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT       NOT NULL,
    action        VARCHAR(50)  NOT NULL,
    resource_type VARCHAR(50),
    resource_id   VARCHAR(255),
    metadata      VARCHAR(2000),
    ip            VARCHAR(45),
    user_agent    VARCHAR(500),
    created_at    TIMESTAMP    NOT NULL
);

CREATE INDEX idx_audit_user_id      ON audit_events (user_id);
CREATE INDEX idx_audit_created_at   ON audit_events (created_at);
CREATE INDEX idx_audit_user_created ON audit_events (user_id, created_at);
