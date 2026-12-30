-- ============================================================================
-- Migration 0001 DOWN — Reversible Rollback for Slak Initial Schema
-- ============================================================================
DROP TRIGGER IF EXISTS trg_journal_lines_no_delete;
DROP TRIGGER IF EXISTS trg_journal_lines_no_update;
DROP TRIGGER IF EXISTS trg_journal_entries_no_delete;
DROP TRIGGER IF EXISTS trg_journal_entries_immutable;
DROP TRIGGER IF EXISTS trg_journal_balance_check;

DROP TABLE IF EXISTS guest_links;
DROP TABLE IF EXISTS consent_records;
DROP TABLE IF EXISTS outbox_events;
DROP TABLE IF EXISTS notification_dedup;
DROP TABLE IF EXISTS journal_lines;
DROP TABLE IF EXISTS journal_entries;
DROP TABLE IF EXISTS accounts;
DROP TABLE IF EXISTS schema_migrations;
