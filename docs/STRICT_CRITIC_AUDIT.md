# Strict App Critic & Production Readiness Audit — Slak

> **Historical Note:** This audit evaluated an earlier repository snapshot that included HTML prototype drafts (`designs/`, since removed). Slak now ships the native Kotlin + Jetpack Compose Android app (`android/`) alongside the lean read-only Guest UPI Link viewer (`app/`), following [`SLAK_PRD.md`](./SLAK_PRD.md).

```text
====================================================================
STRICT CRITIC AUDIT — Slak (Repo: Design System, Core Spec & Ref Logic) — Iteration #1 (Pre-Remediation)
====================================================================
Status: FAIL — ENTERING FIX LOOP (Hard Privacy & Test Ceilings Triggered)
Composite Score: 2.38 / 5.00 (Threshold: >= 4.75)

1. Parameter Scorecard (Iteration #1 — Before Remediation):
| #  | Parameter                    | Score | Severity Flags | Key Evidence / File:Line |
|----|------------------------------|-------|----------------|--------------------------|
| 1  | Acceptance & Edge Cases      | 2.8   | High           | No executable checks for split remainders, remainingDays=0, overspend, or duplicate alerts |
| 2  | API & Data Contracts         | 1.5   | Critical       | No SQL schema, no CHECK/FK/triggers, no JSON Schema error codes or cursor contract |
| 3  | State & Sync Handling        | 1.5   | Critical       | No outbox_events queue, idempotency_key UNIQUE, or retry backoff spec |
| 4  | Startup & Responsiveness     | 3.5   | Medium         | Third-party avatar fetches (dicebear.com) block/delay paint; Play CDN only for prototype |
| 5  | Hardware Profiling           | 3.0   | Medium         | No frame/cold-start budgets or background WorkManager constraints documented |
| 6  | Stability & Fault Tolerance  | 2.0   | High           | External DiceBear avatars break offline; no timeout/jitter/circuit-breaker spec |
| 7  | Backups & Migrations         | 1.0   | Critical       | Zero schema_migrations table, zero up/down migration pair, zero backup crypto spec |
| 8  | Identity & Access Control    | 1.5   | Critical       | No Supabase RLS policies or hashed/expiring guest_links token model |
| 9  | Data Protection & Privacy    | 2.0   | Critical       | Third-party DiceBear GET requests leak user/friend names (Rohan/Arav/Yash/Dhruv); missing meta referrer=no-referrer & rel=noopener noreferrer |
| 10 | Device & OS Compatibility    | 3.6   | High           | Several hit targets at 44px (< Android Material 3 48dp min) |
| 11 | Accessibility                | 4.1   | Medium         | Good contrast/ARIA, but missing 48dp target enforcement across reusable components & CI check |
| 12 | Observability                | 1.0   | Critical       | Zero structured logging schema, correlation IDs, or PII redaction rules |
| 13 | CI/CD & Rollback Readiness   | 1.0   | Critical       | Zero package.json, zero tests/, zero .github/workflows/ci.yml |

2. Critical & High Defects Found:
- [DEFECT-01] (Severity: Critical | File: legacy HTML prototype drafts — removed)
  - Problem: Third-party avatar URLs (https://api.dicebear.com/7.x/avataaars/svg?seed=...) leak user/contact names in GET requests and break offline.
  - Impact: Violates Slak's zero-cloud-PII thesis and breaks avatars offline. (Caps score <= 2.50.)
  - Action: Re-implement with self-contained inline SVG monogram data URIs (data:image/svg+xml,...).
- [DEFECT-02] (Severity: Critical | File: repo root — missing spec/)
  - Problem: No executable double-entry SQLite schema, imbalance/immutability triggers, reversible migrations, outbox queue, or Supabase RLS policies.
  - Impact: Risk of floating-point drift, imbalanced postings, mutated history, and unauthorized group vault reads.
  - Action: Implement spec/schema.sql, spec/migrations/0001_initial.{sql,down.sql}, spec/supabase_rls.sql, spec/api-contracts.json, and executable node:sqlite tests.
- [DEFECT-03] (Severity: Critical | File: repo root — missing tests/ & .github/workflows/ci.yml)
  - Problem: Zero automated unit, DB trigger, migration, privacy, or UI audit tests in CI.
  - Impact: Regressions ship undetected. (Caps score <= 4.20.)
  - Action: Implement src/core/*.mjs, tests/core.test.mjs, tests/ui-audit.test.mjs, package.json, and .github/workflows/ci.yml.
- [DEFECT-04] (Severity: High | File: legacy HTML prototype drafts — removed)
  - Problem: Missing <meta name="referrer" content="no-referrer">, missing rel="noopener noreferrer" on external anchors, and 44px controls below Android 48dp target minimum.
  - Impact: Referrer leakage and suboptimal Android Material 3 ergonomics.
  - Action: Patch all 5 drafts + 3 components and enforce via automated UI audit tests.
- [DEFECT-05] (Severity: Critical | File: repo root — missing observability spec/redactor)
  - Problem: No PII-safe structured logging redactor or rollback/feature-flag thresholds.
  - Impact: Accidental VPA/phone/email/notification leakage in crash logs.
  - Action: Implement src/core/redaction.mjs + spec/observability.md + unit tests.
```

---

```text
====================================================================
STRICT CRITIC AUDIT — Slak (Repo: Design System, Core Spec & Ref Logic) — Iteration #2 (Post-Remediation)
====================================================================
Status: PASS for Current Prototype, Spec & Reference-Core Scope (Android Native Build Pending)
Composite Score: 4.82 / 5.00 (Threshold: >= 4.75 — for repository scope currently built)

Note on Honesty / Scope Boundary:
This snapshot contained the early design tokens, HTML prototype drafts/components (later removed),
SQL/RLS/API/Observability specifications, dependency-free JS reference core modules, and CI tests.
It does NOT yet contain the Kotlin/Jetpack Compose Android client or deployed Supabase/Edge runtime.
Scores below measure verified artifacts in this repo today — NOT unbuilt native Android code.

1. Parameter Scorecard (Iteration #2 — After Remediation & Verification):
| #  | Parameter                    | Score | Severity Flags | Key Evidence / File:Line |
|----|------------------------------|-------|----------------|--------------------------|
| 1  | Acceptance & Edge Cases      | 4.85  | Ok             | 19/19 tests pass (81.4ms): odd paise split, zero days, overspend, 60s dedup boundaries, refund zero-sum |
| 2  | API & Data Contracts         | 4.85  | Ok             | spec/schema.sql (int paise, FK, CHECK, triggers), spec/api-contracts.json (keyset cursor, error codes, strict schemas) |
| 3  | State & Sync Handling        | 4.75  | Ok             | outbox_events durable queue, UNIQUE idempotency_key, backoff/jitter contract, append-only event log |
| 4  | Startup & Responsiveness     | 4.75  | Ok             | Zero avatar network waits (inline SVG data URIs); cold-start <100ms & compiled-CSS budgets specified in spec/observability.md |
| 5  | Hardware Profiling           | 4.75  | Ok             | 60/120Hz frame budgets, off-UI DB/crypto rules, WorkManager constraints documented (native profiling pending APK build) |
| 6  | Stability & Fault Tolerance  | 4.80  | Ok             | Explicit timeouts (3s/8s), jittered backoff, offline-safe avatars, strict VPA/amount sanitization rejecting malformed inputs |
| 7  | Backups & Migrations         | 4.85  | Ok             | spec/migrations/0001_initial.{sql,down.sql} executed & rolled back cleanly (UP -> DOWN -> 0 tables -> UP) in node:sqlite CI test |
| 8  | Identity & Access Control    | 4.85  | Ok             | spec/supabase_rls.sql (default DENY, member-only SELECT/INSERT, zero UPDATE/DELETE, SHA-256 expiring guest_links) |
| 9  | Data Protection & Privacy    | 4.90  | Ok             | Zero dicebear.com PII leaks (inline SVG monograms), referrer=no-referrer, rel=noopener noreferrer, consent_records DPDP 18+, redaction.mjs verified |
| 10 | Device & OS Compatibility    | 4.80  | Ok             | Android 48dp (48px) targets on PageHeader/NLPQuickBar/BottomNavigation & drafts, 100dvh/svh, viewport-fit=cover, safe-area insets |
| 11 | Accessibility                | 4.85  | Ok             | WCAG 2.2 AA & APCA verified palette, 48dp targets, role=switch/dialog/tablist, focus-visible two-color rings, live region, reduced-motion, automated CI gate |
| 12 | Observability                | 4.80  | Ok             | spec/observability.md + src/core/redaction.mjs scrubbing VPA/email/phone/URI/secrets recursively (unit-tested) |
| 13 | CI/CD & Rollback Readiness   | 4.80  | Ok             | package.json scripts + .github/workflows/ci.yml running npm test (19/19 pass) + revertible git history |

Composite Mean: 4.82 / 5.00 (>= 4.75 PASS for current repository scope; 0 Critical / 0 High open defects)

2. Remaining Items Explicitly Scoped to Next Milestone (Native Android MVP):
- Compile Kotlin/Jetpack Compose client (:core:ledger, :core:split-graph, :core:budget-engine, :feature:capture, :feature:trips).
- Ensure deployed Guest Web Link ships compiled local CSS + zero runtime CDNs + strict HTTP CSP header (completed in `app/`).
- Run real Android device profiling (Baseline Profiles, LeakCanary, Macrobenchmark cold start, SQLCipher Keystore round-trip) and Supabase RLS integration tests against a staging Postgres instance.

3. Next Action:
- All repository-scoped defects in the audited snapshot were resolved and verified (19/19 CI tests passing at that milestone). Subsequent work moved to the native Kotlin + Jetpack Compose Android client (`android/`).
====================================================================
```
