-- =====================================================================
-- identity-service - schema inicial
-- Tablas: users, organizations, organization_members, password_reset_tokens
-- =====================================================================

CREATE TABLE users (
    id                  BIGSERIAL PRIMARY KEY,
    email               VARCHAR(255) NOT NULL,
    password_hash       VARCHAR(255) NOT NULL,
    name                VARCHAR(200) NOT NULL,
    company             VARCHAR(200),
    phone               VARCHAR(50),
    status              VARCHAR(50)  NOT NULL,
    verification_token  VARCHAR(255),
    created_at          TIMESTAMP    NOT NULL,
    updated_at          TIMESTAMP,
    last_login_at       TIMESTAMP,
    super_admin         BOOLEAN      NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_user_email UNIQUE (email)
);

CREATE UNIQUE INDEX idx_user_email ON users (email);


CREATE TABLE organizations (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(200) NOT NULL,
    slug        VARCHAR(100) NOT NULL,
    owner_id    BIGINT       NOT NULL,
    created_at  TIMESTAMP    NOT NULL,
    CONSTRAINT uk_org_slug UNIQUE (slug)
);

CREATE INDEX idx_org_owner       ON organizations (owner_id);
CREATE UNIQUE INDEX idx_org_slug ON organizations (slug);


CREATE TABLE organization_members (
    id              BIGSERIAL PRIMARY KEY,
    organization_id BIGINT      NOT NULL,
    user_id         BIGINT      NOT NULL,
    role            VARCHAR(20) NOT NULL,
    joined_at       TIMESTAMP   NOT NULL,
    CONSTRAINT uk_org_member_org_user UNIQUE (organization_id, user_id)
);

CREATE INDEX idx_org_member_org           ON organization_members (organization_id);
CREATE INDEX idx_org_member_user          ON organization_members (user_id);
CREATE UNIQUE INDEX idx_org_member_org_user ON organization_members (organization_id, user_id);


CREATE TABLE password_reset_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    token       VARCHAR(255) NOT NULL,
    expires_at  TIMESTAMP    NOT NULL,
    used_at     TIMESTAMP,
    CONSTRAINT uk_reset_token UNIQUE (token)
);

CREATE UNIQUE INDEX idx_reset_token       ON password_reset_tokens (token);
CREATE INDEX idx_reset_user_expires       ON password_reset_tokens (user_id, expires_at);
