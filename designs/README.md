# Slak — Superdesign Exports & Screen Inventory

- **Superdesign Project ID:** `aa34e592-6330-4a97-899b-cfc497a39154`
- **Canvas URL:** https://superdesign.dev/teams/ff370325-16eb-4027-8391-27688d1b7f3e/projects/aa34e592-6330-4a97-899b-cfc497a39154
- **PRD Source:** [`docs/SLAK_PRD.md`](../docs/SLAK_PRD.md)
- **Design System:** [`.superdesign/design-system.md`](../.superdesign/design-system.md)

## Existing Drafts (Exported Snapshot)

| File | Draft Title | Draft ID | Version | Preview URL |
| :--- | :--- | :--- | :---: | :--- |
| [`pulse-home.html`](./pulse-home.html) | Slak — Pulse Home | `4eb2ef74-26d2-4176-8331-677e23513435` | v1 | https://p.superdesign.dev/draft/4eb2ef74-26d2-4176-8331-677e23513435 |
| [`smart-input.html`](./smart-input.html) | Slak — Smart Input | `7fec2aef-9e5b-475a-8b3f-2a75c5e03248` | v1 | https://p.superdesign.dev/draft/7fec2aef-9e5b-475a-8b3f-2a75c5e03248 |
| [`flow-forecast.html`](./flow-forecast.html) | Flow Forecast — Slak | `f1351aba-a4a5-4b32-ae7f-f7349acbe65c` | v1 | https://p.superdesign.dev/draft/f1351aba-a4a5-4b32-ae7f-f7349acbe65c |
| [`profile.html`](./profile.html) | Slak Profile | `bdbeeae0-214b-4a2c-aa9b-0bd283f8f56d` | v1 | https://p.superdesign.dev/draft/bdbeeae0-214b-4a2c-aa9b-0bd283f8f56d |
| [`nav-perf-update.html`](./nav-perf-update.html) | Slak — Navigation & Performance Update | `f8fd7b1e-a2f2-4542-9b98-ac2ee4ab270b` | v3 | https://p.superdesign.dev/draft/f8fd7b1e-a2f2-4542-9b98-ac2ee4ab270b |

## Reusable Components

| Name | Component ID | Version | Description |
| :--- | :--- | :---: | :--- |
| `PageHeader` | `95322cf4-5470-46bf-9f04-f4f56f05be79` | v1 | Top header with date selector, notifications, and user profile avatar |
| `NLPQuickBar` | `1d58a073-5026-4fe4-af7a-4d4ded6ae583` | v1 | Floating NLP quick input bar for fast transaction entry |
| `BottomNavigation` | `5712b431-1bb6-4caa-af09-847454b97916` | v1 | Bottom navigation bar with 4 main tabs + floating center action area |

## Known Defects & PRD Alignment Gaps (To Fix)

1. **`smart-input.html` stray syntax typo:** Line 161 contains stray `",` before `</body></html>`.
2. **`smart-input.html` split math mismatch:** `"1200 dinner split arav yash dhruv"` splits 4 ways (₹300 each, matching CTA `Log ₹300 Net Spend`), but the chip says `3 friends • ₹400 ea.`. Missing explicit **True Net-Spend breakdown** (`₹1,200 Paid → ₹300 Personal Food + ₹900 Receivable IOU`).
3. **Inconsistent `BottomNavigation` hrefs:** `profile.html` links `activityHref` to the showcase board (`f8fd7b1e`) and `vaultHref` to Smart Input (`7fec2aef`), differing from `pulse-home.html` and `flow-forecast.html`.
4. **Persona / Platform Alignment:** Profile shows `Daniel Park` / `iPhone 15 Pro • iOS 17.3` instead of the Android-first Indian persona (ages 18–26, Tier 1/2 UPI user), and dates use `2024`.

## Missing MVP Screens (From `docs/SLAK_PRD.md`)

- **Double-Entry Ledger / Activity** (internal transfers, refunds, split tags, 60s dedup badge)
- **Budget Hub & Safe-to-Spend Envelopes** (formula breakdown, category caps, sinking funds)
- **Trip & Event Vaults + Group Split Simplification** (min-cash-flow debt graph, offline outbox sync)
- **No-Account Guest Web Settlement Link** (web view with 1-tap `upi://pay` deep link + Slak CTA)
- **1-Tap Notification Shade & Lock Screen Glance Widget Showcase** (core retention loop)
- **60-Second Sunday Pulse Recap** (non-judgmental weekly recap + "Start Fresh" reset)
- **Standalone Slak Pro Upgrade Screen** (`₹79/mo`, `₹599/yr`, `₹1,499 Early-Bird Lifetime`)
- **Onboarding / DPDP Consent & 18+ Age Gate** (zero `READ_SMS`, NotificationListener + Contact Picker opt-in)
- **Waitlist Landing Page** (Days 1–14 validation sprint: *"Split bills without wrecking your personal budget"*)
