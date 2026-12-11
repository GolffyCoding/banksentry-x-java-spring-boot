-- Persist only measured detection evidence and keep adversary simulations in a
-- dedicated schema that the production RuleEngine never consumes.
ALTER TABLE security_events ADD COLUMN processed_at TIMESTAMPTZ;
ALTER TABLE security_events ADD COLUMN risk_confidence NUMERIC(5,2);
ALTER TABLE security_events ADD COLUMN risk_evidence_json TEXT;
CREATE INDEX idx_events_processed_at ON security_events(tenant_id, processed_at DESC);

ALTER TABLE incidents ADD COLUMN verdict VARCHAR(32) NOT NULL DEFAULT 'UNREVIEWED';
ALTER TABLE incidents ADD COLUMN verdict_reviewed_at TIMESTAMPTZ;
CREATE INDEX idx_incidents_verdict ON incidents(tenant_id, verdict, created_at DESC);

CREATE SCHEMA IF NOT EXISTS security_lab;
CREATE TABLE security_lab.attack_runs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    scenario_code VARCHAR(64) NOT NULL,
    attack_family VARCHAR(128) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    attacker_view VARCHAR(255) NOT NULL,
    defense_outcome VARCHAR(255) NOT NULL,
    confidence NUMERIC(5,2),
    evidence_json TEXT NOT NULL,
    run_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_security_lab_runs_tenant_time ON security_lab.attack_runs(tenant_id, run_at DESC);
