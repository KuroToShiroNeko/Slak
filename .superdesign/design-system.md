# Slak Design System & Product Context

> Source of truth for all Superdesign iterations (`aa34e592-6330-4a97-899b-cfc497a39154`).  
> Aligned with [`docs/SLAK_PRD.md`](../docs/SLAK_PRD.md) and extracted from the 5 existing Superdesign drafts.

---

## 1. Product Context & Core Thesis

- **Product:** **Slak** — *Local-First Personal Finance, Smart Budgeting & Frictionless Split Engine.*
- **Core Thesis:** Eliminate the split between **individual cash-flow budgeting** and **shared group ledgers** via *"True Net-Spend Reality."* A ₹3,000 4-person dinner immediately records **₹750 personal Food expense** + **₹2,250 Receivable (IOU) asset**, keeping daily **Safe-to-Spend** accurate in real time.
- **Target Persona:** Indian college students & early-career professionals (ages 18–26), Tier 1/2 cities, UPI-native (5–15 daily micro-transactions), privacy-conscious, Android-first MVP (Kotlin + Jetpack Compose + Material 3).
- **Non-Negotiable Invariants:**
  - Zero `READ_SMS` permission (uses opt-in on-device `NotificationListenerService` + 60-second deduplication).
  - Zero broad `READ_CONTACTS` (uses Android Contact Picker API).
  - Zero-cloud-PII local SQLite/Room ledger + encrypted Google Drive auto-backup.
  - First-class internal transfers & compensating refund/settlement events.
  - India-first pricing: **Free Forever** core + **Slak Pro** (`₹79/mo`, `₹599/yr`, `₹1,499 Early-Bird Lifetime`).
  - Viral wedge: **No-Account Guest Web Links** with native `upi://pay?pa=...&am=...` deep links.

---

## 2. Visual Identity & Aesthetic Direction

- **Mood:** Refined, nature-inspired dark forest fintech — calm, private, zero-guilt, organic luxury (NOT sterile bank white, NOT neon crypto hype).
- **Brand Mark:** Minimal leaf emblem (`lucide:leaf`) inside an electric lime-gold (`#E8D949`) circle with subtle ambient glow (`0 0 20px rgba(232,217,73,0.3)`).
- **Viewport:** Mobile-first Android frame (`375×812` reference canvas, rounded `48px` outer preview shell when showcased). Responsive web viewport only for Guest Settlement Link & Waitlist Landing Page.

---

## 3. Color Tokens

| Token | Hex / Value | Usage |
| :--- | :--- | :--- |
| `bg-canvas` | `#0D1F17` | Outer dark forest canvas, dark text on `#E8D949` buttons |
| `bg-screen` | `#0F2F1F` | Primary app screen background |
| `card-surface` | `linear-gradient(135deg, #1A3A28 0%, #152E20 100%)` | Elevated `.slak-card` surface |
| `card-solid` | `#1A3A28` | Bottom sheets, chips, icon containers |
| `border-forest` | `#264D3A` | Hairline borders, dividers, inactive toggles, dot pattern |
| `accent-lime` | `#E8D949` | Primary brand accent, Safe-to-Spend hero figure, active nav, CTAs |
| `accent-lime-glow` | `rgba(232, 217, 73, 0.4)` | Hero text glow (`slak-glow-lime`), CTA shadow (`0 10px 30px rgba(232,217,73,0.3)`) |
| `semantic-emerald` | `#22C55E` | Receivables ("Owed to You"), splits, privacy verified, positive trends |
| `semantic-red` | `#EF4444` / `#FF5C5C` | Payables ("You Owe"), burn velocity warnings, destructive actions |
| `text-primary` | `#F4F5F7` | Primary headings, amounts, body labels |
| `text-muted` | `#A8B8A8` | Secondary labels, eyebrows, helper text |
| `text-dim` | `#64748B` | Tertiary metadata (e.g., `PAID ₹2,000`) |

---

## 4. Typography

- **UI / Display Font:** `Plus Jakarta Sans` (weights: 400, 500, 600, 700)
  - Screen Titles: bold, tight tracking (`tracking-tighter`), often uppercase italic for brand statements (`Flow Forecast`, `Go Slak Pro`).
  - Body / Labels: `14–15px` medium/semibold; secondary helper copy `11–12px`.
- **Numeric / Mono Font:** `JetBrains Mono` (weights: 400, 500) with `font-variant-numeric: tabular-nums`
  - **Mandatory** on all `₹` currency values, percentages, dates/times, account IDs, and uppercase micro-labels (`10px`, `tracking-[0.2em]` to `[0.25em]`).

---

## 5. Surface, Radius & Effects

- **Cards (`.slak-card`):** `border: 1px solid #264D3A`, `box-shadow: 0 8px 32px 0 rgba(0, 0, 0, 0.4)`, `backdrop-filter: blur(4px)`, plus `.glossy-overlay` (`linear-gradient(180deg, rgba(255,255,255,0.05) 0%, rgba(255,255,255,0) 100%)`).
- **Radii:**
  - Hero / Pricing Cards: `rounded-[40px]`
  - Standard Cards / Sheets: `rounded-[28px]` to `rounded-[32px]` (bottom sheet top: `rounded-t-[48px]`)
  - Primary CTAs / Sub-cards: `rounded-[24px]`
  - Pills / Chips / Toggles / Nav Bar: `rounded-full`
- **Background Textures:** Subtle `.dot-pattern` (`radial-gradient(#264D3A 1px, transparent 1px)`, `24px × 24px`) behind modal sheets; smooth SVG quadratic Bézier wave charts with pulsing indicator dot.
- **Icons:** Iconify (`lucide:*` for UI/system icons, `simple-icons:*` for Indian merchants like Swiggy, Uber, Zomato, PhonePe, GPay).

---

## 6. Motion & Navigation Patterns

- **View Transitions:** Same-origin View Transitions API with named layers (`page-header`, `main-content`, `nlp-bar`, `main-nav`). Content crossfades cleanly (`0.25s ease-out` out, `0.25s ease-in 0.1s` in).
- **Bottom Sheet Entrance:** `slide-up` (`0.4s cubic-bezier(0.16, 1, 0.3, 1)`).
- **Pulse Indicators:** Gentle `animate-pulse` / expanding ring for active device dot and forecast current point.
- **Bottom Navigation Tabs (4 + center action):** `Pulse` (Home) · `Ledger` (Activity) · `[+ Quick Input]` · `Budget / Vaults` · `Profile / Privacy`.

---

## 7. Reusable Superdesign Components (`aa34e592-6330-4a97-899b-cfc497a39154`)

| Component | ID | Version | Notes |
| :--- | :--- | :---: | :--- |
| `PageHeader` | `95322cf4-5470-46bf-9f04-f4f56f05be79` | v1 | Date selector, notification bell, user avatar |
| `NLPQuickBar` | `1d58a073-5026-4fe4-af7a-4d4ded6ae583` | v1 | Floating quick input bar |
| `BottomNavigation` | `5712b431-1bb6-4caa-af09-847454b97916` | v1 | 4 main tabs + floating center action |

---

## 8. Design System Fidelity Constraint

Use ONLY the fonts (`Plus Jakarta Sans`, `JetBrains Mono`), colors (`#0D1F17`, `#0F2F1F`, `#1A3A28`, `#152E20`, `#264D3A`, `#E8D949`, `#22C55E`, `#EF4444`/`#FF5C5C`, `#F4F5F7`, `#A8B8A8`, `#64748B`), radii (`rounded-[24px]`–`rounded-[48px]`), `.slak-card` glossy gradient surface, and `lucide:*` / `simple-icons:*` Iconify icons defined above. Do NOT introduce random fonts, purple/pink/blue neon gradients, or light-mode bank layouts.
