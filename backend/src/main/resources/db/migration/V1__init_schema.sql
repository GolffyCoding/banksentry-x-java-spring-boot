-- ============================================================
-- BANKSENTRY X — Initial schema (V1)
-- ============================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ---------- tenants ----------
CREATE TABLE tenants (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code         VARCHAR(64)  NOT NULL UNIQUE,
    name         VARCHAR(255) NOT NULL,
    description  TEXT,
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- ---------- users ----------
CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id     BIGINT REFERENCES tenants(id) ON DELETE CASCADE,
    username      VARCHAR(64)  NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    email         VARCHAR(255),
    display_name  VARCHAR(255),
    role          VARCHAR(64)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_users_tenant ON users(tenant_id);

-- ---------- connectors ----------
CREATE TABLE connectors (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id    BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name         VARCHAR(255) NOT NULL,
    type         VARCHAR(64)  NOT NULL,
    status       VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    config_json  TEXT,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_connectors_tenant ON connectors(tenant_id);

-- ---------- detection_rules ----------
CREATE TABLE detection_rules (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id       BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name            VARCHAR(255) NOT NULL,
    description     TEXT,
    event_type      VARCHAR(128) NOT NULL,
    conditions_json TEXT         NOT NULL,
    severity        VARCHAR(32)  NOT NULL DEFAULT 'MEDIUM',
    enabled         BOOLEAN      NOT NULL DEFAULT TRUE,
    priority        INT          NOT NULL DEFAULT 100,
    version         INT          NOT NULL DEFAULT 1,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_rules_tenant ON detection_rules(tenant_id);
CREATE INDEX idx_rules_event  ON detection_rules(event_type);

-- ---------- response_policies ----------
CREATE TABLE response_policies (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id          BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    name               VARCHAR(255) NOT NULL,
    description        TEXT,
    level              VARCHAR(8)   NOT NULL,
    action_type        VARCHAR(64)  NOT NULL,
    conditions_json    TEXT,
    auto_execute       BOOLEAN      NOT NULL DEFAULT FALSE,
    requires_approval  BOOLEAN      NOT NULL DEFAULT FALSE,
    enabled            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_policies_tenant ON response_policies(tenant_id);

-- ---------- security_events ----------
CREATE TABLE security_events (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id       BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    event_id        VARCHAR(64)  NOT NULL,
    event_type      VARCHAR(128) NOT NULL,
    source_system   VARCHAR(128),
    connector_id    BIGINT REFERENCES connectors(id) ON DELETE SET NULL,
    event_time      TIMESTAMPTZ  NOT NULL,
    ingestion_time  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    entities_json   TEXT,
    attributes_json TEXT,
    risk_score      NUMERIC(5,2),
    risk_level      VARCHAR(16),
    processed       BOOLEAN      NOT NULL DEFAULT FALSE,
    trace_id        VARCHAR(64),
    schema_version  VARCHAR(16)  NOT NULL DEFAULT '1.0',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE(tenant_id, event_id)
);
CREATE INDEX idx_events_tenant      ON security_events(tenant_id);
CREATE INDEX idx_events_type        ON security_events(event_type);
CREATE INDEX idx_events_time        ON security_events(event_time DESC);
CREATE INDEX idx_events_risk_level  ON security_events(risk_level);

-- ---------- incidents ----------
CREATE TABLE incidents (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id              BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    title                  VARCHAR(255) NOT NULL,
    severity               VARCHAR(32)  NOT NULL DEFAULT 'MEDIUM',
    status                 VARCHAR(32)  NOT NULL DEFAULT 'OPEN',
    risk_score             NUMERIC(5,2),
    confidence             NUMERIC(5,2) DEFAULT 0.50,
    affected_entities_json TEXT,
    summary                TEXT,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    closed_at              TIMESTAMPTZ
);
CREATE INDEX idx_incidents_tenant  ON incidents(tenant_id);
CREATE INDEX idx_incidents_status  ON incidents(status);
CREATE INDEX idx_incidents_severity ON incidents(severity);

-- ---------- incident_events ----------
CREATE TABLE incident_events (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id  BIGINT NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    event_id     BIGINT NOT NULL REFERENCES security_events(id) ON DELETE CASCADE,
    added_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(incident_id, event_id)
);
CREATE INDEX idx_incident_events_incident ON incident_events(incident_id);

-- ---------- evidence_records ----------
CREATE TABLE evidence_records (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id   BIGINT NOT NULL REFERENCES incidents(id) ON DELETE CASCADE,
    type          VARCHAR(64)  NOT NULL,
    content_json  TEXT,
    source        VARCHAR(255),
    collected_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    hash          VARCHAR(128)
);
CREATE INDEX idx_evidence_incident ON evidence_records(incident_id);

-- ---------- response_actions ----------
CREATE TABLE response_actions (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id         BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    incident_id       BIGINT REFERENCES incidents(id) ON DELETE SET NULL,
    action_type       VARCHAR(64)  NOT NULL,
    level             VARCHAR(8)   NOT NULL,
    target_resource   VARCHAR(255),
    reason_codes_json TEXT,
    risk_level        VARCHAR(16),
    approval_state    VARCHAR(32)  NOT NULL DEFAULT 'AUTO',
    execution_state   VARCHAR(32)  NOT NULL DEFAULT 'REQUESTED',
    requested_by      VARCHAR(128),
    policy_version    INT,
    idempotency_key   VARCHAR(128),
    rollback_reference VARCHAR(128),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    executed_at       TIMESTAMPTZ,
    verified_at       TIMESTAMPTZ
);
CREATE INDEX idx_actions_tenant   ON response_actions(tenant_id);
CREATE INDEX idx_actions_incident ON response_actions(incident_id);
CREATE INDEX idx_actions_state    ON response_actions(execution_state);

-- ---------- audit_events ----------
CREATE TABLE audit_events (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id     BIGINT REFERENCES tenants(id) ON DELETE CASCADE,
    actor         VARCHAR(128) NOT NULL,
    action        VARCHAR(128) NOT NULL,
    resource_type VARCHAR(64),
    resource_id   VARCHAR(128),
    details_json  TEXT,
    timestamp     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    hash          VARCHAR(128)
);
CREATE INDEX idx_audit_tenant    ON audit_events(tenant_id);
CREATE INDEX idx_audit_timestamp ON audit_events(timestamp DESC);

-- ---------- ai_agents ----------
CREATE TABLE ai_agents (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id           BIGINT REFERENCES tenants(id) ON DELETE CASCADE,
    name                VARCHAR(128) NOT NULL,
    role                VARCHAR(128) NOT NULL,
    purpose             TEXT,
    tool_allowlist_json TEXT,
    token_budget        INT NOT NULL DEFAULT 4096,
    timeout_sec         INT NOT NULL DEFAULT 30,
    max_steps           INT NOT NULL DEFAULT 8,
    model_version       VARCHAR(64),
    prompt_version      VARCHAR(64),
    enabled             BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_agents_tenant ON ai_agents(tenant_id);

-- ---------- threat_intel ----------
CREATE TABLE threat_intel (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id       BIGINT REFERENCES tenants(id) ON DELETE CASCADE,
    indicator_type  VARCHAR(32)  NOT NULL,
    indicator_value VARCHAR(255) NOT NULL,
    reputation      VARCHAR(32)  NOT NULL DEFAULT 'SUSPICIOUS',
    source          VARCHAR(128),
    confidence      NUMERIC(5,2) DEFAULT 0.50,
    first_seen      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_seen       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at      TIMESTAMPTZ,
    license         VARCHAR(128)
);
CREATE INDEX idx_threatintel_tenant  ON threat_intel(tenant_id);
CREATE INDEX idx_threatintel_type    ON threat_intel(indicator_type);

-- ---------- ai_sessions ----------
CREATE TABLE ai_sessions (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id     BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    incident_id   BIGINT REFERENCES incidents(id) ON DELETE SET NULL,
    agent_id      BIGINT REFERENCES ai_agents(id) ON DELETE SET NULL,
    status        VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    messages_json TEXT,
    token_used    INT NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_aisessions_tenant ON ai_sessions(tenant_id);

-- ---------- system_settings ----------
-- NOTE: "key"/"value" are SQL reserved words in several engines (H2, SQL standard);
-- use setting_key / setting_value for portability across PostgreSQL and H2.
CREATE TABLE system_settings (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id    BIGINT REFERENCES tenants(id) ON DELETE CASCADE,
    category     VARCHAR(64) NOT NULL,
    setting_key  VARCHAR(128) NOT NULL,
    setting_value TEXT,
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(tenant_id, category, setting_key)
);
CREATE INDEX idx_settings_tenant ON system_settings(tenant_id);
