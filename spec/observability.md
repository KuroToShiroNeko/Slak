# Slak — Observability, Privacy Redaction, Backup & Rollback Spec

## 1. Structured Logging & Strict PII Redaction

Every client/edge log emits structured JSON with **zero PII**:

```json
{
  "ts": "2026-12-30T16:30:00.000Z",
  "level": "INFO",
  "module": "core.split-graph",
  "event": "split.posted",
  "correlationId": "01941a2e-...",
  "durationMs": 4,
  "status": "OK"
}
```

**Mandatory Redaction Denylist (`src/core/redaction.mjs`):**
- Keys scrubbed recursively (case-insensitive): `vpa`, `upi`, `upi_id`, `phone`, `mobile`, `email`, `name`, `contact_name`, `merchant_raw`, `notification_text`, `sms`, `token`, `authorization`, `cookie`, `secret`, `password`, `key`.
- Inline regex scrubbing: UPI VPAs (`[\w.\-]{2,}@[a-zA-Z]{2,}`), emails, Indian mobile numbers (`(\+?91[\-\s]?)?[6-9]\d{9}`), and `upi://pay?...` query payloads.

## 2. Encrypted Backup & Migration Strategy

- **At-Rest Local DB:** SQLCipher AES-256-CBC (HMAC-SHA512) with key wrapped in Android Keystore (`StrongBox` when available).
- **Zero-Knowledge Auto-Backup (Google Drive AppDataFolder):**
  - Export WAL-checkpointed snapshot -> compress -> encrypt with **AES-256-GCM** (random 96-bit nonce per backup, key derived from user passphrase or hardware-backed recovery key).
  - Manifest stores `{ schemaVersion, sha256Ciphertext, createdAtMs, appVersion }`.
  - Restore verifies SHA-256 + GCM tag **before** replacing local DB (atomic rename; keeps `.bak` rollback copy until integrity check passes).
- **Migrations:** Strict forward-only in production with tested `down` scripts (`spec/migrations/0001_initial.down.sql`) verified in CI against `node:sqlite`.

## 3. Production Hardening Notes (Web / Android Transition)

- **Prototype vs. Production Assets:** Superdesign canvas previews intentionally use Tailwind Play CDN (`https://cdn.tailwindcss.com`) and Iconify CDN for live editing. **Production builds MUST replace runtime Tailwind Play CDN with pre-compiled CSS + bundled local Lucide icons + self-hosted `Plus Jakarta Sans` / `JetBrains Mono` subsets (`font-display: optional/swap`), plus strict CSP (`default-src 'self'; img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'self'`).**
- **Hardware Budgets:**
  - Android cold start target: `< 100 ms` to first frame (baseline profile + lazy WorkManager init).
  - Main-thread frame budget: `<= 8 ms` (120Hz) / `<= 16 ms` (60Hz); zero synchronous DB/crypto on UI thread.
  - Background WorkManager anomaly scan: once per day on unmetered/idle constraints.

## 4. Feature Flags, Staged Rollout & Rollback

- Risky features (`notif_parser_v2`, `trip_vault_sync`, `guest_web_links`, `on_device_ocr`) sit behind local/remote boolean kill-switches defaulting to **off** until staged rollout checks pass (`1% -> 10% -> 50% -> 100%`).
- Alert thresholds: crash-free sessions `< 99.5%`, ledger imbalance trigger count `> 0` (page immediately), sync dead-letter rate `> 1%`.
- Fast rollback: revert feature flag immediately (`< 60 s`) or revert last Superdesign draft via `revert-design-draft --to-version <n>`.
