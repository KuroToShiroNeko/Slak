-- ============================================================================
-- Migration 0001 UP — Slak Initial Production Schema (Local SQLite)
-- ============================================================================
-- Delegates to canonical schema definitions and records version 1.
-- Executed in CI by tests/core.test.mjs using Node 24 built-in node:sqlite.

INSERT OR IGNORE INTO schema_migrations (version, name, applied_at_ms)
VALUES (1, '0001_initial_double_entry_ledger', 1767110400000);
