ALTER TABLE connectors ADD COLUMN IF NOT EXISTS last_test_status VARCHAR(16);
ALTER TABLE connectors ADD COLUMN IF NOT EXISTS last_test_message VARCHAR(500);
ALTER TABLE connectors ADD COLUMN IF NOT EXISTS last_test_at TIMESTAMPTZ;
ALTER TABLE connectors ADD COLUMN IF NOT EXISTS last_test_latency_ms INT;
ALTER TABLE connectors ADD COLUMN IF NOT EXISTS last_records_received INT;
