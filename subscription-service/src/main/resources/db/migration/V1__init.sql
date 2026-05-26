-- =====================================================================
-- subscription-service - schema inicial
-- Tablas: subscriptions, usage, invoices, usage_idempotency
-- =====================================================================

CREATE TABLE subscriptions (
    id                       BIGSERIAL PRIMARY KEY,
    user_id                  BIGINT      NOT NULL,
    organization_id          BIGINT,
    plan                     VARCHAR(50) NOT NULL,
    status                   VARCHAR(50) NOT NULL,
    start_date               TIMESTAMP   NOT NULL,
    end_date                 TIMESTAMP,
    next_billing_date        TIMESTAMP,
    external_subscription_id VARCHAR(255),
    created_at               TIMESTAMP   NOT NULL,
    updated_at               TIMESTAMP
);

CREATE INDEX idx_sub_user_id ON subscriptions (user_id);
CREATE INDEX idx_sub_status  ON subscriptions (status);


CREATE TABLE usage (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT    NOT NULL,
    period_year     INTEGER   NOT NULL,
    period_month    INTEGER   NOT NULL,
    message_count   INTEGER   NOT NULL DEFAULT 0,
    created_at      TIMESTAMP NOT NULL,
    updated_at      TIMESTAMP,
    CONSTRAINT uk_usage_user_period UNIQUE (user_id, period_year, period_month)
);

CREATE INDEX idx_usage_user_id        ON usage (user_id);
CREATE UNIQUE INDEX idx_usage_period  ON usage (user_id, period_year, period_month);


CREATE TABLE invoices (
    id              BIGSERIAL PRIMARY KEY,
    organization_id BIGINT,
    user_id         BIGINT          NOT NULL,
    period_start    DATE            NOT NULL,
    period_end      DATE            NOT NULL,
    amount          NUMERIC(19, 2)  NOT NULL,
    currency        VARCHAR(3)      NOT NULL DEFAULT 'ARS',
    status          VARCHAR(20)     NOT NULL,
    created_at      TIMESTAMP       NOT NULL,
    file_path       VARCHAR(500),
    CONSTRAINT uk_invoice_user_period UNIQUE (user_id, period_start)
);

CREATE INDEX idx_invoice_user_id         ON invoices (user_id);
CREATE INDEX idx_invoice_organization_id ON invoices (organization_id);
CREATE INDEX idx_invoice_period          ON invoices (period_start, period_end);


CREATE TABLE usage_idempotency (
    id              BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL,
    user_id         BIGINT       NOT NULL,
    created_at      TIMESTAMP    NOT NULL,
    CONSTRAINT uk_usage_user_idempotency UNIQUE (user_id, idempotency_key)
);
