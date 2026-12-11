-- V2: Audit hash-chain column + JWT revocation table (hardening H-02, H-03)
-- Applies on top of V1 for PostgreSQL deployments. (H2 profile uses ddl-auto=create-drop
-- and builds these columns from the entities, so this migration is skipped there.)

-- Audit chain: each event records the hash of the immediately preceding event,
-- so single-event tampering breaks the chain (event N+1 still references the old hash).
ALTER TABLE audit_events ADD COLUMN IF NOT EXISTS prev_hash VARCHAR(128);

-- Revoked JWT blacklist (server-side logout / session kill for stateless tokens).
CREATE TABLE IF NOT EXISTS revoked_tokens (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    token_hash  VARCHAR(128) NOT NULL,
    username    VARCHAR(128) NOT NULL,
    revoked_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    expires_at  TIMESTAMPTZ  NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_revoked_token_hash ON revoked_tokens(token_hash);
