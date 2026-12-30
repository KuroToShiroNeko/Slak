# Slak — Primary Native Android App (Kotlin + Jetpack Compose + SQLite)

This is the **primary Slak application** built natively in **Kotlin + Jetpack Compose + Material 3 + Jetpack Glance** with a native Android **`SQLiteOpenHelper` double-entry database (DB v3)** (zero stock data, integer `Long` paise arithmetic, `BigDecimal` `MoneyCodec`, full immutability & balance triggers, `outbox_events`, `consent_records`, `pending_upi_alerts`, WAL mode, foreign keys).

## Modules
| Module | Responsibility |
| :--- | :--- |
| `:core:ledger` | `Paise`, `MoneyCodec` (exact `BigDecimal` parsing & Indian grouping), immutable `JournalEntry`, compensating refunds, 60s `NotificationDeduplicator`, `BackupCrypto` (AES-256-GCM + PBKDF2-HMAC-SHA256 `.slakbak`) + `LedgerTest.kt` (`5/5`) |
| `:core:split-graph` | Exact paise remainder `SplitEngine`, min-cash-flow `simplifyDebts`, sanitized `buildUpiPayUri` + `SplitEngineTest.kt` (`3/3`) |
| `:core:budget-engine` | Overflow-safe `SafeToSpendCalculator` (`BigInteger` intermediate; `STEADY`, `EXACT_ZERO`, `OVER_BUDGET`) + `SafeToSpendTest.kt` (`1/1`) |
| `:feature:capture` | `ExpenseNlpParser`, `AutoRule`, `UpiNotificationParser` (pure KMP-ready Kotlin) + `CaptureTest.kt` (`3/3`) |
| `:feature:trips` | Append-only `OutboxEvent` queue, `TripSyncEngine` (`flushOutbox` with idempotent duplicate acceptance & dead-letter backoff), zero-PII `GuestLinkCodec` + `TripsTest.kt` (`3/3`) |
| `:app` | Native SQLite DB v3 (`SlakDatabase.kt`), `DeviceKeystore` (Android Keystore AES-256-GCM), `StateFlow` `SlakStateHolder.kt` (`Dispatchers.IO` + `Mutex`), all 5 Compose screens, **Jetpack Glance Safe-to-Spend home-screen widget** (`SlakGlanceWidget.kt`), SAF encrypted `.slakbak` export/restore (works straight to Google Drive with zero `INTERNET`), opt-in `SlakNotificationListenerService` (**zero `READ_SMS`**), **zero `READ_CONTACTS`**, **zero `INTERNET`**, adaptive vector launcher icon + `SlakAppUnitTest.kt` (`5/5`) |

## Verified Builds & Tests
- **All 6 Kotlin JUnit suites:** `20/20` passed (`0` failures, `0` errors)
- **R8-shrunk Release APK:** `app-release-unsigned.apk` (**`1.87 MB`**, `1,957,322 bytes`), `:app:lintVitalRelease` **0 errors**
- **Debug APK:** `app-debug.apk` (**`16.67 MB`**, `17,479,463 bytes`)

## Enabling Signed Release APKs on GitHub Actions
Generate a keystore locally (never commit `.jks` files to git):

```powershell
keytool -genkeypair -v -keystore slak-release.jks -alias slak -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("slak-release.jks")) | Set-Clipboard
```

Then add these 4 repository secrets under **Settings → Secrets and variables → Actions**:
- `SLAK_KEYSTORE_BASE64` (copied base64 string)
- `SLAK_KEYSTORE_PASSWORD`
- `SLAK_KEY_ALIAS` (`slak`)
- `SLAK_KEY_PASSWORD`

[`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml) automatically detects those secrets, builds the **signed ~1.9 MB R8 release APK**, deletes the temp keystore immediately after, and publishes to GitHub Releases (`latest` + `v*` tags). Without those secrets, CI falls back cleanly to `app-debug.apk`.
