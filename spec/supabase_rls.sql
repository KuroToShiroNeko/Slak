-- ============================================================================
-- Slak Supabase PostgreSQL RLS Policies (Shared Trip Vaults + Guest Links ONLY)
-- Invariant: Personal financial ledgers NEVER exist in PostgreSQL.
-- Only append-only shared group event logs & expiring read-only guest links.
-- ============================================================================

-- Enable strict Row-Level Security on every table (default DENY ALL)
ALTER TABLE trip_vaults ENABLE ROW LEVEL SECURITY;
ALTER TABLE trip_members ENABLE ROW LEVEL SECURITY;
ALTER TABLE trip_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE guest_links ENABLE ROW LEVEL SECURITY;

-- Members may read only vaults they explicitly belong to
CREATE POLICY trip_vaults_select_member
  ON trip_vaults FOR SELECT
  USING (
    EXISTS (
      SELECT 1 FROM trip_members tm
      WHERE tm.trip_vault_id = trip_vaults.id
        AND tm.user_id = auth.uid()
        AND tm.revoked_at IS NULL
    )
  );

-- Append-only event insertion: authenticated active members only (zero UPDATE/DELETE)
CREATE POLICY trip_events_insert_member
  ON trip_events FOR INSERT
  WITH CHECK (
    auth.uid() = actor_user_id
    AND EXISTS (
      SELECT 1 FROM trip_members tm
      WHERE tm.trip_vault_id = trip_events.trip_vault_id
        AND tm.user_id = auth.uid()
        AND tm.revoked_at IS NULL
    )
  );

CREATE POLICY trip_events_select_member
  ON trip_events FOR SELECT
  USING (
    EXISTS (
      SELECT 1 FROM trip_members tm
      WHERE tm.trip_vault_id = trip_events.trip_vault_id
        AND tm.user_id = auth.uid()
        AND tm.revoked_at IS NULL
    )
  );

-- Explicit deny on UPDATE/DELETE (append-only immutable group ledger)
-- No UPDATE or DELETE policies defined -> RLS rejects all mutations.

-- Guest links are NEVER queried directly by anon role; served via Edge Worker
-- verifying SHA-256(token), expires_at > now(), revoked = false with rate limits.
