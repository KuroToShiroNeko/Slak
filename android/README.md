# Slak — Primary Native Android App (Kotlin + Jetpack Compose + SQLite)

This is the **real primary Slak application** built in **Kotlin + Jetpack Compose + Material 3** with a native Android **`SQLiteOpenHelper` double-entry database** (zero stock data, integer `Long` paise arithmetic, SQLite balance & immutability triggers, WAL mode, foreign keys).

## Modules
| Module | Responsibility |
| :--- | :--- |
| `:core:ledger` | `Paise` value class, immutable `JournalEntry`, compensating refunds, 60s `NotificationDeduplicator` + `LedgerTest.kt` |
| `:core:split-graph` | Exact paise remainder `SplitEngine`, min-cash-flow `simplifyDebts`, sanitized `buildUpiPayUri` + `SplitEngineTest.kt` |
| `:core:budget-engine` | `SafeToSpendCalculator` (`STEADY`, `EXACT_ZERO`, `OVER_BUDGET`) + `SafeToSpendTest.kt` |
| `:feature:capture` | `ExpenseNlpParser`, `AutoRule`, `UpiNotificationParser` (pure KMP-ready Kotlin) + `CaptureTest.kt` |
| `:feature:trips` | Append-only `OutboxEvent` queue (full-jitter backoff), zero-PII `GuestLinkCodec` + `TripsTest.kt` |
| `:app` | Native SQLite DB (`SlakDatabase.kt`), `StateFlow` `SlakStateHolder.kt`, all 5 Compose screens (`Onboarding`, `Pulse`, `Split`, `Forecast`, `Privacy`), opt-in `SlakNotificationListenerService` (**zero `READ_SMS`**), privacy-strict `AndroidManifest.xml` (**zero `READ_CONTACTS`**, `allowBackup="false"`) |

## Building & Testing
- **On GitHub Actions (Automatic):** [`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml) runs JUnit unit tests across all 5 modules, builds **`app-debug.apk`**, and uploads **`Slak-debug-apk`** as a downloadable build artifact.
- **In Android Studio (Local):** Open `android/` with Android Studio Ladybug+ (JDK 17+).
