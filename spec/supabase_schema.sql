-- ============================================================================
-- Slak — Supabase PostgreSQL Schema (Optional Shared Trip Vault Sync ONLY)
-- Invariant: Personal financial ledgers NEVER exist in PostgreSQL.
-- Pair with spec/supabase_rls.sql immediately after applying this migration.
-- ============================================================================

CREATE TABLE IF NOT EXISTS trip_vaults (
  id              TEXT PRIMARY KEY CHECK (length(id) BETWEEN 1 AND 64 AND id ~ '^[A-Za-z0-9._:-]+$'),
  label           TEXT NOT NULL CHECK (length(trim(label)) BETWEEN 1 AND 60),
  created_by      UUID NOT NULL REFERENCES auth.users(id),
  created_at_ms   BIGINT NOT NULL CHECK (created_at_ms > 0)
);

CREATE TABLE IF NOT EXISTS trip_members (
  trip_vault_id   TEXT NOT NULL REFERENCES trip_vaults(id) ON DELETE RESTRICT,
  user_id         UUID NOT NULL REFERENCES auth.users(id),
  member_ref      TEXT NOT NULL CHECK (length(trim(member_ref)) BETWEEN 1 AND 64),
  joined_at_ms    BIGINT NOT NULL CHECK (joined_at_ms > 0),
  revoked_at      TIMESTAMPTZ,
  PRIMARY KEY (trip_vault_id, user_id),
  UNIQUE (trip_vault_id, member_ref)
);

CREATE TABLE IF NOT EXISTS trip_events (
  id              BIGSERIAL PRIMARY KEY,
  idempotency_key TEXT NOT NULL UNIQUE CHECK (length(trim(idempotency_key)) BETWEEN 8 AND 128),
  trip_vault_id   TEXT NOT NULL REFERENCES trip_vaults(id) ON DELETE RESTRICT,
  actor_user_id   UUID NOT NULL REFERENCES auth.users(id),
  event_type      TEXT NOT NULL CHECK (event_type IN ('SPLIT_CREATED', 'SETTLEMENT_RECORDED', 'REFUND_RECORDED')),
  amount_paise    BIGINT NOT NULL CHECK (amount_paise > 0 AND amount_paise <= 10000000000),
  currency        CHAR(3) NOT NULL DEFAULT 'INR' CHECK (currency ~ '^[A-Z]{3}$'),
  occurred_at_ms  BIGINT NOT NULL CHECK (occurred_at_ms > 0),
  shares_json     JSONB NOT NULL CHECK (jsonb_typeof(shares_json) = 'array' AND pg_column_size(shares_json) <= 8192),
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_trip_events_vault_time
  ON trip_events (trip_vault_id, occurred_at_ms DESC);

-- Read-only guest links: accessed strictly by guest-link Edge Function via service_role.
CREATE TABLE IF NOT EXISTS guest_links (
  id              TEXT PRIMARY KEY CHECK (length(id) BETWEEN 1 AND 64),
  trip_vault_id   TEXT NOT NULL REFERENCES trip_vaults(id) ON DELETE RESTRICT,
  token_sha256    TEXT NOT NULL UNIQUE CHECK (length(token_sha256) = 64 AND token_sha256 ~ '^[0-9a-f]{64}$'),
  payload_json    JSONB NOT NULL CHECK (jsonb_typeof(payload_json) = 'object' AND pg_column_size(payload_json) <= 16384),
  expires_at_ms   BIGINT NOT NULL CHECK (expires_at_ms > 0),
  revoked         BOOLEAN NOT NULL DEFAULT false,
  created_at_ms   BIGINT NOT NULL CHECK (created_at_ms > 0)
);

-- Explicit least-privilege lockdown: anon/authenticated roles must never query guest_links directly.
REVOKE ALL ON TABLE guest_links FROM anon, authenticated;
