# Slak — Native Android Multi-Module Scaffold (Kotlin + Jetpack Compose)

This directory mirrors the Slak PRD architecture (`docs/SLAK_PRD.md`), `spec/schema.sql`, and `.superdesign/design-system.md` 1:1.

## Modules
| Module | Responsibility |
| :--- | :--- |
| `:core:ledger` | `Paise` integer value class, immutable `JournalEntry` double-entry validator, compensating refunds, 60s `NotificationDeduplicator` |
| `:core:split-graph` | Exact paise remainder `SplitEngine`, greedy min-cash-flow `simplifyDebts`, injection-safe `buildUpiPayUri` |
| `:core:budget-engine` | Deterministic `SafeToSpendCalculator` (`STEADY`, `EXACT_ZERO`, `OVER_BUDGET`) |
| `:feature:capture` | On-device `UpiNotificationParser` (opt-in `NotificationListenerService`, **zero `READ_SMS`**) |
| `:feature:trips` | Append-only `OutboxEvent` queue with full-jitter exponential backoff |
| `:app` | Material 3 Compose `SlakTheme` (exact WCAG/APCA forest palette), `MainActivity`, privacy-strict `AndroidManifest.xml` (**zero `READ_SMS`**, **zero `READ_CONTACTS`**, `allowBackup="false"`) |

## Opening in Android Studio
1. Open `android/` as a project in Android Studio Ladybug+ (JDK 17+).
2. Sync Gradle with `gradle/libs.versions.toml`.
3. Note: The CI container for this repo currently runs Node 24 tests on the matching reference core (`src/core/*.mjs`) and SQLite schema (`spec/schema.sql`). Android APK builds and real-device profiling (Baseline Profiles, LeakCanary, SQLCipher Keystore backup/restore) require an Android SDK environment.
