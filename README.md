<div align="center">

# Slak

**Local-First Personal Finance, Smart Budgeting & Frictionless Split Engine**

Split group bills without wrecking your personal budget — powered by an immutable double-entry ledger, zero cloud PII, and exact integer paise math.

[![CI](https://github.com/KuroToShiroNeko/Slak/actions/workflows/ci.yml/badge.svg)](https://github.com/KuroToShiroNeko/Slak/actions/workflows/ci.yml)
[![Deploy Pages](https://github.com/KuroToShiroNeko/Slak/actions/workflows/deploy-pages.yml/badge.svg)](https://github.com/KuroToShiroNeko/Slak/actions/workflows/deploy-pages.yml)
![Tests](https://img.shields.io/badge/tests-31%2F31%20passing-4ADE80?style=flat&labelColor=0D1F17)
![Screens](https://img.shields.io/badge/superdesign-11%20MVP%20screens-E8D949?style=flat&labelColor=0D1F17)
![Strict Critic](https://img.shields.io/badge/strict%20critic-4.82%2F5.00-4ADE80?style=flat&labelColor=0D1F17)

**[Launch Web App (GitHub Pages)](https://kurotoshironeko.github.io/Slak/)** · **[Superdesign Canvas](https://superdesign.dev/teams/ff370325-16eb-4027-8391-27688d1b7f3e/projects/aa34e592-6330-4a97-899b-cfc497a39154)** · **[Master PRD](./docs/SLAK_PRD.md)** · **[Strict Critic Audit](./docs/STRICT_CRITIC_AUDIT.md)**

</div>

---

## Preview

| Core Screens Showcase (`1280×800`) | Smart Input Split Sheet (`375×812`) |
| :---: | :---: |
| ![Slak Core Screens Showcase](./docs/assets/showcase-board.png) | ![Slak Smart Input Split Sheet](./docs/assets/smart-input.png) |

> **Note:** The screenshots above are real live captures of the verified Superdesign UI drafts (`Showcase Board v7` and `Smart Input v5`). The production web app in [`app/`](./app) implements the same design system with **zero stock data** — starting from a clean, empty onboarding screen on first load.

---

## Why Slak?

Conventional finance apps force a false choice between **accurate personal budgets** and **shared group expenses**:

| Reality | What other apps do | What Slak does |
| :--- | :--- | :--- |
| **₹3,000 dinner split 4 ways** | Logs ₹3,000 personal spend, wrecking your monthly budget | Posts **₹750 Food expense** + **₹2,250 Receivable (IOU)** instantly |
| **Daily micro-transactions** | High manual friction or cloud SMS scraping for lending ads | Local-first ledger + **60s duplicate alert guard** + NLP quick entry |
| **Group bill settlement** | Mandatory app installs and daily paywalls | **Min-cash-flow simplification** + validated `upi://pay` deep links |
| **Floating-point rounding** | Loses ₹0.01 across odd splits | **Integer paise math** + deterministic remainder distribution |

---

## Live Functional Web App (`app/` — Zero Stock Data)

Deployed automatically to GitHub Pages via [`.github/workflows/deploy-pages.yml`](./.github/workflows/deploy-pages.yml) as a **zero-dependency, offline-safe `83.1 KB` bundle** with a strict Content Security Policy (zero inline scripts, zero Tailwind Play CDN, zero third-party trackers, zero `dicebear.com` / `placehold.co` requests):

- **Clean First-Run Onboarding:** Zero pre-filled names, transactions, or fake balances. Enter your own display name, optional UPI handle, monthly income, fixed bills, savings goal, cycle length, and **DPDP 18+ age gate**.
- **Dynamic Safe-to-Spend Engine:** Real-time allowance formula (`(Income − Fixed Bills − Savings Goal − Net Spend) ÷ Remaining Days`) handling `remainingDays = 0` and overspend states cleanly.
- **Natural-Language Smart Entry & Splitting:** Type e.g. `1200 dinner split friend1 friend2` with live preview across **`Equal`**, **`Exact (₹)`**, and **`Shares`** modes — guaranteed zero lost paise.
- **Double-Entry Invariants:** Supports **Personal Expense**, **Split Expense**, **Income**, **Internal Transfer** (excluded from spend burn), **Settlement**, and **Immutable Compensating Refunds** (posted entries are never mutated or deleted).
- **60-Second Duplicate Alert Guard:** Warns before posting an identical amount within ±60 seconds of a prior entry.
- **Min-Cash-Flow Debt Simplification + `upi://pay` Builder:** Computes minimal settlement transfers and copies injection-safe `upi://pay?pa=...&am=...&cu=INR` deep links.
- **Sinking Funds, Category Envelopes, Auto-Rules & Sunday Pulse:** Create savings goals, set monthly category caps tracked live against double-entry ledger lines, add custom **IF-THEN merchant auto-rules**, filter activity (`All`/`Splits`/`Personal`/`Income`/`Transfers`/`Refunds`), expand any entry to inspect its **exact balanced `DR`/`CR` journal lines**, and run a guilt-free **Start fresh cycle** reset.
- **Zero-Account Shareable Guest Links (`#guest=...`):** Generate self-contained, expiring, read-only settlement URLs containing **only** simplified balances and `upi://pay` links — zero backend required and zero personal budget data shared.
- **Privacy, Backups & Portability:** Export **CSV**, download/restore validated **JSON backups**, toggle DPDP consents, and permanently wipe local data with two-step confirmation.

---

## Architecture Overview

```mermaid
flowchart TD
    UI["Slak Web App (app/) + Android Roadmap"] --> P["NLP Parser (app/parser.mjs)"]
    UI --> L["Double-Entry Ledger (src/core/ledger.mjs)"]
    UI --> S["Split Graph & UPI URI (src/core/split-graph.mjs)"]
    UI --> B["Safe-to-Spend Engine (src/core/safe-to-spend.mjs)"]
    L --> DB["Local Storage (Web) / SQLite Room (Android)"]
    S --> DB
    B --> DB
    DB --> BK["CSV / JSON Export & Encrypted Drive Backup Spec"]
    L --> R["PII Redactor (src/core/redaction.mjs)"]
    S -. "Append-only outbox only" .-> SB["Supabase RLS (spec/supabase_rls.sql)"]
```

### Repository Structure

| Path | Purpose |
| :--- | :--- |
| [`app/`](./app) | Production zero-stock-data local-first web app (`index.html`, `styles.css`, `main.mjs`, `parser.mjs`) |
| [`src/core/`](./src/core) | Single-source-of-truth core modules (`ledger.mjs`, `split-graph.mjs`, `safe-to-spend.mjs`, `redaction.mjs`) |
| [`spec/`](./spec) | Executable SQLite schema with triggers (`schema.sql`), reversible migrations (`0001_initial.{sql,down.sql}`), Supabase RLS (`supabase_rls.sql`), JSON Schema API contracts (`api-contracts.json`), and observability/redaction spec |
| [`tests/`](./tests) | Automated unit, SQLite trigger/migration, NLP parser, zero-stock-data, privacy, and UI/a11y/48dp audit suites |
| [`android/`](./android) | Native Android Kotlin + Jetpack Compose multi-module scaffold (`:core:ledger`, `:core:split-graph`, `:core:budget-engine`, `:feature:capture`, `:feature:trips`, `:app` with zero `READ_SMS` / `READ_CONTACTS`) |
| [`designs/`](./designs) | Complete set of **11 synced Superdesign UI drafts**, reusable Petite-Vue components (`v3`), and polish audit trail |
| [`docs/`](./docs) | Master PRD ([`SLAK_PRD.md`](./docs/SLAK_PRD.md)), Strict Critic Audit ([`STRICT_CRITIC_AUDIT.md`](./docs/STRICT_CRITIC_AUDIT.md)), and README screenshots |
| [`scripts/build.mjs`](./scripts/build.mjs) | Production bundle builder producing `dist/` with prohibited-CDN and stock-data assertions |
| [`.github/workflows/`](./.github/workflows) | CI verification (`ci.yml`) and GitHub Pages deployment (`deploy-pages.yml`) |

---

## Verified Design System & Accessibility

All neutrals, borders, shadows, and semantic accents share one forest-green hue family — verified against **WCAG 2.2 AA** and **APCA** on the lightest elevated card (`#1A3A28`):

| Token | Hex | Contrast on `#1A3A28` | APCA `Lc` | Role |
| :--- | :--- | :---: | :---: | :--- |
| Canvas / Screen | `#0D1F17` / `#0F2F1F` | — | — | App backgrounds |
| Primary Text | `#EBF2EC` | `10.98:1` | `-91.9` | Headings, body, amounts |
| Muted Text | `#B8CBB8` | `7.31:1` | `-65.9` | Labels, eyebrows |
| Accent Lime | `#E8D949` | `8.60:1` | `-75.7` | Safe-to-Spend, primary CTAs |
| Positive Emerald | `#4ADE80` | `7.17:1` | `-65.3` | Receivables, verified privacy |
| Negative Coral | `#FCA5A5` | `6.59:1` | `-60.4` | Payables, alerts, danger actions |

Interactive hit targets meet **`48×48px`** (Android Material 3 `48dp` + iOS `44pt` + WCAG 2.5.8). Full keyboard focus rings, skip links, `aria-live` announcements, `tabular-nums slashed-zero` monospace values, and `prefers-reduced-motion` are enforced by [`tests/ui-audit.test.mjs`](./tests/ui-audit.test.mjs).

---

## Local Development & Verification

Requires **Node.js `>= 22.5`** (tested on Node `24.x` with built-in `node:test` and `node:sqlite`):

```bash
# Run all 23 unit, SQLite trigger/migration, parser, privacy & UI audit tests
npm test

# Build the zero-dependency production bundle into dist/
npm run build

# Serve dist/ locally (ES modules require HTTP, not file://)
npx serve dist
```

### Quality Gates (`23 / 23` Passing)
- `core:ledger` — Double-entry balance check, float rejection, zero-sum compensating refunds, ±60s dedup boundaries
- `core:split-graph` — Exact paise remainder splits, shares math, min-cash-flow simplification, strict `upi://pay` sanitization
- `core:budget-engine` — Safe-to-Spend steady, `remainingDays = 0`, and overspend guards
- `observability:redaction` — Recursive scrubbing of VPAs, emails, phones, URIs, and secret keys
- `spec:sqlite` — Real `node:sqlite` execution of imbalance/immutability triggers, unique idempotency keys, and reversible `UP → DOWN → UP` migrations
- `app:parser` & `app:production` — NLP parsing, strict CSP, zero `innerHTML`, zero runtime CDNs, zero stock data
- `ui-audit` — 5 drafts & 3 reusable components checked for `48dp` targets, contrast tokens, zero `dicebear.com` / `placehold.co`, and `referrer=no-referrer`

### Enabling GitHub Pages (One-Time Repo Setting)
1. Open **Repository Settings → Pages**.
2. Set **Source** to **GitHub Actions**.
3. Every push to `main` runs `npm test` → `npm run build` → deploys `dist/` to `https://kurotoshironeko.github.io/Slak/`.

---

## Roadmap

- [x] **Design System & Complete Superdesign Suite** — All **11 MVP screens** polished, audited, and synced (`0` warnings)
- [x] **Core Specs & Reference Engine** — Double-entry SQLite schema, triggers, migrations, Supabase RLS, API contracts, PII redactor
- [x] **Zero-Stock-Data Functional Web App + GitHub Pages CI/CD** — Onboarding, double-entry ledger + `DR`/`CR` inspector, filters, envelopes, IF-THEN auto-rules, sinking funds, `#guest=...` read-only UPI settlement links, backups & CSV export
- [x] **Android Multi-Module Kotlin/Compose Scaffold (`android/`)** — `:core:ledger`, `:core:split-graph`, `:core:budget-engine`, `:feature:capture`, `:feature:trips`, Material 3 `SlakTheme`, privacy-strict `AndroidManifest.xml` (ready to open & compile in Android Studio)
- [ ] **Android APK & Device Validation** — Room DAOs, `NotificationListenerService` binding, Jetpack Glance widget receiver, SQLCipher Keystore backup, Baseline Profiles & LeakCanary (requires Android SDK)
- [ ] **Hosted Supabase Sync & Edge Guest Links** — Deploy `spec/supabase_rls.sql` + Edge Worker for multi-device trip sync

---

## Documentation

- [Master Product, Architecture & GTM PRD](./docs/SLAK_PRD.md)
- [Strict App Critic & Production Readiness Audit (`2.38 → 4.82 / 5.00`)](./docs/STRICT_CRITIC_AUDIT.md)
- [MVP Polish Audit Report (Passes 1–8 + Round 2 Live Fixes)](./designs/POLISH_AUDIT.md)
- [Design System Tokens & Contracts](./.superdesign/design-system.md)
- [Observability, Redaction & Rollback Spec](./spec/observability.md)
