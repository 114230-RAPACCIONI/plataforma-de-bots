-- =====================================================================
-- bot-catalog-service - schema inicial
-- Tablas: bots (con BotConfig embedded), bot_versions, bot_custom_params
-- =====================================================================

CREATE TABLE bots (
    id                    VARCHAR(100) PRIMARY KEY,
    name                  VARCHAR(200) NOT NULL,
    type                  VARCHAR(50)  NOT NULL,
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    description           VARCHAR(1000),
    user_id               BIGINT,
    organization_id       BIGINT,
    published_version_id  BIGINT,
    -- BotConfig @Embedded (columnas con prefijo config_)
    config_system_prompt        VARCHAR(2000),
    config_temperature          DOUBLE PRECISION,
    config_max_tokens           INTEGER,
    config_model                VARCHAR(100),
    config_maintain_context     BOOLEAN,
    config_max_context_messages INTEGER,
    config_rag_enabled          BOOLEAN,
    config_rag_top_k            INTEGER
);


-- @ElementCollection Map<String,String> customParams del BotConfig embebido.
-- JoinColumn(name = "bot_id") referencia bots.id (VARCHAR100).
CREATE TABLE bot_custom_params (
    bot_id      VARCHAR(100) NOT NULL,
    param_key   VARCHAR(255) NOT NULL,
    param_value VARCHAR(255),
    PRIMARY KEY (bot_id, param_key),
    CONSTRAINT fk_bot_custom_params_bot FOREIGN KEY (bot_id) REFERENCES bots (id) ON DELETE CASCADE
);


CREATE TABLE bot_versions (
    id                          BIGSERIAL PRIMARY KEY,
    bot_id                      VARCHAR(100) NOT NULL,
    version_number              INTEGER      NOT NULL,
    status                      VARCHAR(20)  NOT NULL,
    version_system_prompt       VARCHAR(2000),
    version_temperature         DOUBLE PRECISION,
    version_max_tokens          INTEGER,
    version_model               VARCHAR(100),
    version_maintain_context    BOOLEAN,
    version_max_context_messages INTEGER,
    version_rag_enabled         BOOLEAN,
    version_rag_top_k           INTEGER,
    created_at                  TIMESTAMP    NOT NULL
);

CREATE INDEX idx_bot_version_bot_id     ON bot_versions (bot_id);
CREATE INDEX idx_bot_version_bot_status ON bot_versions (bot_id, status);
