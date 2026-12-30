# Slak — Superdesign Exports & Screen Inventory

- **Superdesign Project ID:** `aa34e592-6330-4a97-899b-cfc497a39154`
- **Canvas URL:** https://superdesign.dev/teams/ff370325-16eb-4027-8391-27688d1b7f3e/projects/aa34e592-6330-4a97-899b-cfc497a39154
- **PRD Source:** [`docs/SLAK_PRD.md`](../docs/SLAK_PRD.md)
- **Design System:** [`.superdesign/design-system.md`](../.superdesign/design-system.md)
- **Polish Audit Report:** [`designs/POLISH_AUDIT.md`](./POLISH_AUDIT.md)

## Existing Drafts (Synced & Live-Verified in Superdesign)

| File | Draft Title | Draft ID | Version | Preview URL |
| :--- | :--- | :--- | :---: | :--- |
| [`pulse-home.html`](./pulse-home.html) | Slak — Pulse Home | `4eb2ef74-26d2-4176-8331-677e23513435` | **v4** (Live PASS) | https://p.superdesign.dev/draft/4eb2ef74-26d2-4176-8331-677e23513435 |
| [`smart-input.html`](./smart-input.html) | Slak — Smart Input | `7fec2aef-9e5b-475a-8b3f-2a75c5e03248` | **v5** (Live PASS) | https://p.superdesign.dev/draft/7fec2aef-9e5b-475a-8b3f-2a75c5e03248 |
| [`flow-forecast.html`](./flow-forecast.html) | Flow Forecast — Slak | `f1351aba-a4a5-4b32-ae7f-f7349acbe65c` | **v4** (Live PASS) | https://p.superdesign.dev/draft/f1351aba-a4a5-4b32-ae7f-f7349acbe65c |
| [`profile.html`](./profile.html) | Slak Profile | `bdbeeae0-214b-4a2c-aa9b-0bd283f8f56d` | **v5** (Live PASS) | https://p.superdesign.dev/draft/bdbeeae0-214b-4a2c-aa9b-0bd283f8f56d |
| [`nav-perf-update.html`](./nav-perf-update.html) | Slak — Navigation & Performance Update | `f8fd7b1e-a2f2-4542-9b98-ac2ee4ab270b` | **v7** (Live PASS) | https://p.superdesign.dev/draft/f8fd7b1e-a2f2-4542-9b98-ac2ee4ab270b |

## Reusable Components (Synced & Live-Verified)

| Name | Source Template | Component ID | Version | Description |
| :--- | :--- | :--- | :---: | :--- |
| `PageHeader` | [`components/page-header.html`](./components/page-header.html) | `95322cf4-5470-46bf-9f04-f4f56f05be79` | **v3** (Hardened) | Semantic `<button>` header (`48dp`), month selector, bell, offline `RM` SVG monogram |
| `NLPQuickBar` | [`components/nlp-quick-bar.html`](./components/nlp-quick-bar.html) | `1d58a073-5026-4fe4-af7a-4d4ded6ae583` | **v3** (Hardened) | Flow-safe `16px` quick input bar (`48dp` controls) flush above `BottomNavigation` |
| `BottomNavigation` | [`components/bottom-navigation.html`](./components/bottom-navigation.html) | `5712b431-1bb6-4caa-af09-847454b97916` | **v3** (Hardened) | 5-slot nav (`48dp` min width/height, `Pulse`/`Split`/`+` FAB/`Forecast`/`Privacy`) |

## Missing MVP Screens (Next Up, From `docs/SLAK_PRD.md`)

- **Double-Entry Ledger / Activity** (internal transfers, refunds, split tags, 60s dedup badge)
- **Budget Hub & Safe-to-Spend Envelopes** (formula breakdown, category caps, sinking funds)
- **Trip & Event Vaults + Group Split Simplification** (min-cash-flow debt graph, offline outbox sync)
- **No-Account Guest Web Settlement Link** (web view with 1-tap `upi://pay` deep link + Slak CTA)
- **1-Tap Notification Shade & Lock Screen Glance Widget Showcase** (core retention loop)
- **60-Second Sunday Pulse Recap** (non-judgmental weekly recap + "Start Fresh" reset)
- **Standalone Slak Pro Upgrade Screen** (`₹79/mo`, `₹599/yr`, `₹1,499` early-bird lifetime)
- **Onboarding / DPDP Consent & 18+ Age Gate** (zero `READ_SMS`, NotificationListener + Contact Picker opt-in)
- **Waitlist Landing Page** (Days 1–14 validation sprint: *"Split bills without wrecking your personal budget"*)
