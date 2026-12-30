<div align="center">

# Slak

**Local-First Android Personal Finance, Smart Budgeting & Frictionless Split Engine**

Split group bills without wrecking your personal budget — built natively in **Kotlin + Jetpack Compose + SQLite** with integer paise math, zero `READ_SMS`, and zero cloud PII.

[![Android Release APK](https://github.com/KuroToShiroNeko/Slak/actions/workflows/android-ci.yml/badge.svg)](https://github.com/KuroToShiroNeko/Slak/actions/workflows/android-ci.yml)
[![CI](https://github.com/KuroToShiroNeko/Slak/actions/workflows/ci.yml/badge.svg)](https://github.com/KuroToShiroNeko/Slak/actions/workflows/ci.yml)
[![Deploy Guest Link](https://github.com/KuroToShiroNeko/Slak/actions/workflows/deploy-pages.yml/badge.svg)](https://github.com/KuroToShiroNeko/Slak/actions/workflows/deploy-pages.yml)
![Platform](https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-4ADE80?style=flat&labelColor=0D1F17)
![Screens](https://img.shields.io/badge/superdesign-11%20MVP%20screens-E8D949?style=flat&labelColor=0D1F17)

**[Download Latest Android APK](https://github.com/KuroToShiroNeko/Slak/releases/latest)** · **[Guest UPI Link Viewer](https://kurotoshironeko.github.io/Slak/)** · **[Superdesign Canvas](https://superdesign.dev/teams/ff370325-16eb-4027-8391-27688d1b7f3e/projects/aa34e592-6330-4a97-899b-cfc497a39154)** · **[Master PRD](./docs/SLAK_PRD.md)**

</div>

---

## Preview

| Core Screens Showcase (`1280×800`) | Smart Input Split Sheet (`375×812`) |
| :---: | :---: |
| ![Slak Core Screens Showcase](./docs/assets/showcase-board.png) | ![Slak Smart Input Split Sheet](./docs/assets/smart-input.png) |

---

## Why Slak?

| Reality | Other apps | Slak |
| :--- | :--- | :--- |
| **₹3,000 dinner split 4 ways** | Logs ₹3,000 personal spend, corrupting your budget | Posts **₹750 Food expense** + **₹2,250 Receivable (IOU)** instantly |
| **Daily UPI alerts** | Cloud SMS scraping for lending ads | Opt-in on-device `NotificationListenerService` (**zero `READ_SMS`**) + **60s deduplication** |
| **Group bill settlement** | Mandatory sign-ups & daily paywalls | **Min-cash-flow simplification** + read-only **Guest `upi://pay` Web Links** |
| **Floating-point rounding** | Loses ₹0.01 across odd splits | **`Long` integer paise math** + deterministic remainder distribution |

---

## Native Android App (`android/` — Kotlin + Jetpack Compose + SQLite)

The primary Slak product lives in [`android/`](./android):

- **Zero Stock Data First-Run Onboarding:** Enter your own name, optional UPI handle, monthly income, fixed bills, savings goal, remaining cycle days, and **DPDP 18+ age gate**.
- **Native SQLite Double-Entry Ledger (`SlakDatabase.kt`):** WAL mode, foreign keys, `Long` paise-only math, `CHECK` constraints, `trg_journal_balance_check` (`SUM(debits) == SUM(credits)`), and `trg_journal_entries_immutable` triggers.
- **All 5 Compose Material 3 Screens (`SlakScreens.kt`):** `Onboarding`, `Pulse` (Safe-to-Spend hero, Owed/Owe, simplified debts + `upi://pay` + share guest link, expandable `DR`/`CR` journal inspector, immutable compensating refunds, sinking funds), `Split` (Expense/Income/Internal Transfer, live NLP parser, 60s duplicate warning), `Forecast` (category envelopes, IF-THEN auto-rules, Sunday Pulse fresh cycle reset), and `Privacy` (DPDP toggles, opt-in UPI listener shortcut, CSV export, 2-step permanent wipe, `v1.0.0` version label).
- **KMP-Ready Pure Kotlin Modules + JUnit Tests:** `:core:ledger`, `:core:split-graph`, `:core:budget-engine`, `:feature:capture`, `:feature:trips` (verified passing locally with JDK 17 + Gradle `8.11.1` + Android SDK `35` → **`app-debug.apk` `10.54 MB`**).
- **Google Play & DPDP Compliance:** Strictly **zero `READ_SMS`**, strictly **zero `READ_CONTACTS`**, `allowBackup="false"`.

### Installing & Updating the APK via GitHub Releases
- **Automatic updates on every push/tag:** [`.github/workflows/android-ci.yml`](./.github/workflows/android-ci.yml) runs all 5 Kotlin JUnit test suites, compiles `app-debug.apk`, and publishes **`Slak-latest.apk`** to the rolling `latest` release (plus **`Slak-vX.Y.Z.apk`** for every `v*` git tag).
- **Direct link:** `https://github.com/KuroToShiroNeko/Slak/releases/latest`
- **Build locally:**
  ```powershell
  gradle -p android :core:ledger:test :core:split-graph:test :core:budget-engine:test :feature:capture:test :feature:trips:test :app:assembleDebug
  & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "android\app\build\outputs\apk\debug\app-debug.apk"
  ```

---

## Read-Only Guest UPI Web Link (`app/`)

Per the PRD, friends without Slak shouldn't need an app install to settle up. [`app/`](./app) contains **only** the lightweight, zero-login, read-only Guest Settlement Link viewer (`#guest=...`) deployed to GitHub Pages (`https://kurotoshironeko.github.io/Slak/`). It stores **zero personal budget data**, runs **zero `localStorage`**, uses strict CSP, and links straight to the latest Android APK release.

---

## Repository Structure

| Path | Purpose |
| :--- | :--- |
| [`android/`](./android) | **Primary native Android Kotlin + Jetpack Compose + SQLite app** (6 Gradle modules + JUnit tests) |
| [`app/`](./app) | Ultra-lean read-only **Guest UPI Settlement Link** web viewer (`index.html`, `styles.css`, `guest.mjs`, `parser.mjs`) |
| [`src/core/`](./src/core) | Mirror JS reference modules powering the Guest Link + fast Node CI contract checks |
| [`spec/`](./spec) | Canonical SQLite schema (`schema.sql`), reversible migrations (`0001_initial.{sql,down.sql}`), Supabase RLS (`supabase_rls.sql`), API contracts (`api-contracts.json`), observability/redaction spec |
| [`designs/`](./designs) | All **11 synced Superdesign UI drafts**, reusable `v3` components, and polish audit report |
| [`tests/`](./tests) | Automated unit, SQLite trigger/migration, guest-link, privacy, and UI/a11y/48dp audit suites (`31/31` passing) |
| [`docs/`](./docs) | Master PRD ([`SLAK_PRD.md`](./docs/SLAK_PRD.md)), Strict Critic Audit ([`STRICT_CRITIC_AUDIT.md`](./docs/STRICT_CRITIC_AUDIT.md)), and screenshots |
| [`.github/workflows/`](./.github/workflows) | `android-ci.yml` (Kotlin tests + APK release), `ci.yml` (contract/UI gates), `deploy-pages.yml` (Guest Link viewer) |

---

## Releasing a New APK Version

```bash
git tag v1.0.1
git push origin v1.0.1
```

Tagging `v1.0.1` automatically builds `Slak-v1.0.1.apk`, runs all Kotlin JUnit tests, creates a GitHub Release with generated release notes, and updates the `latest` download link.
