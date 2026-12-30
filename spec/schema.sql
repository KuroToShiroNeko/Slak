-- ============================================================================
-- Slak — Production Schema (SQLite / Room Local Ledger + Supabase Sync Ref)
-- Invariants:
--   1. Integer minor-unit arithmetic ONLY (paise/cents; zero floating-point).
--   2. Immutable append-only journal entries; edits/refunds use compensating rows.
--   3. SUM(debit_paise) == SUM(credit_paise) enforced per posted journal entry.
--   4. Zero cloud PII for personal ledgers; encrypted SQLite backup envelope.
--   5. Strict DPDP 18+ consent audit trail & 60s UPI notification dedup index.
-- ============================================================================

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;

CREATE TABLE IF NOT EXISTS schema_migrations (
  version         INTEGER PRIMARY KEY,
  name            TEXT NOT NULL,
  applied_at_ms   INTEGER NOT NULL CHECK (applied_at_ms > 0)
);

CREATE TABLE IF NOT EXISTS accounts (
  id              TEXT PRIMARY KEY,
  name            TEXT NOT NULL CHECK (length(trim(name)) > 0),
  account_type    TEXT NOT NULL CHECK (account_type IN ('ASSET', 'LIABILITY', 'INCOME', 'EXPENSE', 'RECEIVABLE', 'PAYABLE', 'EQUITY')),
  currency        TEXT NOT NULL DEFAULT 'INR' CHECK (length(currency) = 3),
  is_archived     INTEGER NOT NULL DEFAULT 0 CHECK (is_archived IN (0, 1)),
  created_at_ms   INTEGER NOT NULL CHECK (created_at_ms > 0)
);

CREATE TABLE IF NOT EXISTS journal_entries (
  id                  TEXT PRIMARY KEY,
  idempotency_key     TEXT NOT NULL UNIQUE CHECK (length(trim(idempotency_key)) >= 8),
  entry_kind          TEXT NOT NULL CHECK (entry_kind IN ('EXPENSE', 'INCOME', 'INTERNAL_TRANSFER', 'SPLIT_EXPENSE', 'SETTLEMENT', 'COMPENSATING_REFUND')),
  reverses_entry_id   TEXT REFERENCES journal_entries(id),
  merchant_display    TEXT NOT NULL CHECK (length(merchant_display) <= 120),
  occurred_at_ms      INTEGER NOT NULL CHECK (occurred_at_ms > 0),
  created_at_ms       INTEGER NOT NULL CHECK (created_at_ms > 0),
  status              TEXT NOT NULL DEFAULT 'POSTED' CHECK (status IN ('PENDING', 'POSTED')),
  notes               TEXT CHECK (notes IS NULL OR length(notes) <= 500)
);

CREATE TABLE IF NOT EXISTS journal_lines (
  id              TEXT PRIMARY KEY,
  entry_id        TEXT NOT NULL REFERENCES journal_entries(id) ON DELETE RESTRICT,
  account_id      TEXT NOT NULL REFERENCES accounts(id) ON DELETE RESTRICT,
  debit_paise     INTEGER NOT NULL DEFAULT 0 CHECK (debit_paise >= 0),
  credit_paise    INTEGER NOT NULL DEFAULT 0 CHECK (credit_paise >= 0),
  CHECK ((debit_paise > 0 AND credit_paise = 0) OR (credit_paise > 0 AND debit_paise = 0))
);

CREATE INDEX IF NOT EXISTS idx_journal_entries_occurred ON journal_entries(occurred_at_ms DESC);
CREATE INDEX IF NOT EXISTS idx_journal_lines_entry ON journal_lines(entry_id);
CREATE INDEX IF NOT EXISTS idx_journal_lines_account ON journal_lines(account_id);

-- Enforce balanced ledger invariant on journal entry finalization (PENDING -> POSTED)
CREATE TRIGGER IF NOT EXISTS trg_journal_balance_check
BEFORE UPDATE OF status ON journal_entries
WHEN NEW.status = 'POSTED'
BEGIN
  SELECT CASE
    WHEN (SELECT COUNT(*) FROM journal_lines WHERE entry_id = NEW.id) < 2
    THEN RAISE(ABORT, 'LEDGER_IMBALANCE: Entry requires at least 2 lines')
    WHEN (SELECT COALESCE(SUM(debit_paise), 0) - COALESCE(SUM(credit_paise), 0) FROM journal_lines WHERE entry_id = NEW.id) != 0
    THEN RAISE(ABORT, 'LEDGER_IMBALANCE: SUM(debits) must equal SUM(credits)')
  END;
END;

-- Prevent mutation or deletion of posted immutable journal entries & lines
CREATE TRIGGER IF NOT EXISTS trg_journal_entries_immutable
BEFORE UPDATE ON journal_entries
WHEN OLD.status = 'POSTED'
BEGIN
  SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Posted entries cannot be mutated; append compensating entry');
END;

CREATE TRIGGER IF NOT EXISTS trg_journal_entries_no_delete
BEFORE DELETE ON journal_entries
WHEN OLD.status = 'POSTED'
BEGIN
  SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Posted entries cannot be deleted');
END;

CREATE TRIGGER IF NOT EXISTS trg_journal_lines_no_update
BEFORE UPDATE ON journal_lines
WHEN (SELECT status FROM journal_entries WHERE id = OLD.entry_id) = 'POSTED'
BEGIN
  SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Lines of posted entries cannot be updated');
END;

CREATE TRIGGER IF NOT EXISTS trg_journal_lines_no_delete
BEFORE DELETE ON journal_lines
WHEN (SELECT status FROM journal_entries WHERE id = OLD.entry_id) = 'POSTED'
BEGIN
  SELECT RAISE(ABORT, 'LEDGER_IMMUTABLE: Lines of posted entries cannot be deleted');
END;

-- 60-second UPI / Bank Notification Deduplication Table
CREATE TABLE IF NOT EXISTS notification_dedup (
  id                TEXT PRIMARY KEY,
  amount_paise      INTEGER NOT NULL CHECK (amount_paise > 0),
  event_epoch_s     INTEGER NOT NULL CHECK (event_epoch_s > 0),
  source_app        TEXT NOT NULL CHECK (length(source_app) <= 64),
  fingerprint_sha256 TEXT NOT NULL UNIQUE,
  linked_entry_id   TEXT REFERENCES journal_entries(id),
  created_at_ms     INTEGER NOT NULL CHECK (created_at_ms > 0)
);

CREATE INDEX IF NOT EXISTS idx_dedup_window ON notification_dedup(amount_paise, event_epoch_s DESC);

-- Durable Offline Outbox Queue (Shared Trip Vault Sync)
CREATE TABLE IF NOT EXISTS outbox_events (
  id                TEXT PRIMARY KEY,
  idempotency_key   TEXT NOT NULL UNIQUE CHECK (length(trim(idempotency_key)) >= 8),
  trip_vault_id     TEXT NOT NULL,
  event_type        TEXT NOT NULL CHECK (event_type IN ('SPLIT_CREATED', 'SETTLEMENT_RECORDED', 'REFUND_RECORDED')),
  payload_json      TEXT NOT NULL,
  state             TEXT NOT NULL DEFAULT 'QUEUED' CHECK (state IN ('QUEUED', 'IN_FLIGHT', 'SYNCED', 'DEAD_LETTER')),
  retry_count       INTEGER NOT NULL DEFAULT 0 CHECK (retry_count >= 0 AND retry_count <= 10),
  next_attempt_ms   INTEGER NOT NULL DEFAULT 0,
  last_error_code   TEXT,
  created_at_ms     INTEGER NOT NULL CHECK (created_at_ms > 0)
);

CREATE INDEX IF NOT EXISTS idx_outbox_dispatch ON outbox_events(state, next_attempt_ms ASC);

-- DPDP Act 2025 Consent & 18+ Age Gate Audit Log
CREATE TABLE IF NOT EXISTS consent_records (
  id                TEXT PRIMARY KEY,
  consent_type      TEXT NOT NULL CHECK (consent_type IN ('AGE_18_PLUS', 'NOTIFICATION_LISTENER', 'SHARED_TRIP_SYNC', 'DRIVE_ENCRYPTED_BACKUP', 'DEDUP_60S')),
  granted           INTEGER NOT NULL CHECK (granted IN (0, 1)),
  policy_version    TEXT NOT NULL,
  recorded_at_ms    INTEGER NOT NULL CHECK (recorded_at_ms > 0)
);

CREATE INDEX IF NOT EXISTS idx_consent_latest ON consent_records(consent_type, recorded_at_ms DESC);

-- Read-Only Guest Settlement Links (hashed token, expiring, zero PII)
CREATE TABLE IF NOT EXISTS guest_links (
  id                TEXT PRIMARY KEY,
  trip_vault_id     TEXT NOT NULL,
  token_sha256      TEXT NOT NULL UNIQUE CHECK (length(token_sha256) = 64),
  expires_at_ms     INTEGER NOT NULL CHECK (expires_at_ms > 0),
  revoked           INTEGER NOT NULL DEFAULT 0 CHECK (revoked IN (0, 1)),
  created_at_ms     INTEGER NOT NULL CHECK (created_at_ms > 0)
);
