# Slak Design System & Product Context

> Source of truth for all Superdesign iterations (`aa34e592-6330-4a97-899b-cfc497a39154`).  
> Aligned with [`docs/SLAK_PRD.md`](../docs/SLAK_PRD.md) and upgraded through `mvp-polish-audit` (Passes 1–8).

---

## 1. Product Context & Core Thesis

- **Product:** **Slak** — *Local-First Personal Finance, Smart Budgeting & Frictionless Split Engine.*
- **Core Thesis:** Eliminate the split between **individual cash-flow budgeting** and **shared group ledgers** via *"True Net-Spend Reality."* A ₹3,000 4-person dinner immediately records **₹750 personal Food expense** + **₹2,250 Receivable (IOU) asset**, keeping daily **Safe-to-Spend** accurate in real time.
- **Target Persona:** Indian college students & early-career professionals (ages 18–26), Tier 1/2 cities, UPI-native (5–15 daily micro-transactions), privacy-conscious, Android-first MVP (Kotlin + Jetpack Compose + Material 3).
- **Non-Negotiable Invariants:**
  - Zero `READ_SMS` permission (opt-in on-device `NotificationListenerService` + 60-second deduplication).
  - Zero broad `READ_CONTACTS` (Android Contact Picker API).
  - Zero-cloud-PII local SQLite/Room ledger + encrypted Google Drive auto-backup.
  - First-class internal transfers & compensating refund/settlement events.
  - India-first pricing: **Free Forever** core + **Slak Pro** (`₹79/mo`, `₹599/yr`, `₹1,499` early-bird lifetime).
  - Viral wedge: **No-Account Guest Web Links** with native `upi://pay?pa=...&am=...` deep links.

---

## 2. Visual Identity & Aesthetic Direction

- **Mood:** Grounded, nature-inspired dark forest fintech — calm, private, zero-guilt, tactile.
- **Brand Mark:** Minimal leaf emblem (`lucide:leaf`) inside an electric lime-gold (`#E8D949`) circle with ambient forest glow.
- **Viewport:** Mobile-first Android frame (`375×812` reference canvas, `100dvh` app shells, `100svh` showcase/landing heroes, `viewport-fit=cover` + `env(safe-area-inset-*)`).

---

## 3. Forest-Unified Color Tokens (WCAG 2.2 AA & APCA Verified)

All neutrals, borders, shadows, and text share one cool-forest hue family (eliminated off-hue cool slate `#64748B` and failing reds `#EF4444` / `#FF5C5C`). Contrast ratios measured against the lightest elevated card `#1A3A28`:

| Token | Value | Contrast on `#1A3A28` | APCA `Lc` | Usage |
| :--- | :--- | :---: | :---: | :--- |
| `--slak-bg-canvas` | `#0D1F17` | — | — | Outer canvas & ink on `#E8D949` buttons (`11.79:1`, `Lc 80.2`) |
| `--slak-bg-screen` | `#0F2F1F` | — | — | Primary screen background & `<meta theme-color>` |
| `--slak-surface-1` | `#152E20` | — | — | Card gradient end / recessed container |
| `--slak-surface-2` | `#1A3A28` | — | — | Card gradient start / sheets / control surface |
| `--slak-surface-3` | `#214632` | — | — | Hover/active elevated surface shift |
| `--slak-border` | `rgba(184, 203, 184, 0.14)` | — | — | Crisp forest-tinted card hairline |
| `--slak-border-strong` | `#264D3A` | — | — | Dividers, focus halos, dashed slots |
| `--slak-text-primary` | `#EBF2EC` | `10.98:1` ✅ | `-91.9` ✅ | Headings, amounts, primary copy |
| `--slak-text-muted` | `#B8CBB8` | `7.31:1` ✅ | `-65.9` ✅ | Secondary labels, descriptions, eyebrows |
| `--slak-text-dim` | `#9DB4A0` | `5.64:1` ✅ | `-52.3` ✅ | Tertiary metadata, timestamps, muted icons |
| `--slak-accent` | `#E8D949` | `8.60:1` ✅ | `-75.7` ✅ | Primary accent, Safe-to-Spend hero, CTAs |
| `--slak-positive` | `#4ADE80` | `7.17:1` ✅ | `-65.3` ✅ | Receivables, splits, verified privacy, gains |
| `--slak-negative` | `#FCA5A5` | `6.59:1` ✅ | `-60.4` ✅ | Payables, burn velocity alerts, destructive copy |
| `--slak-negative-accent` | `#FF7A7A` | `4.95:1` ✅ | `-46.8` | Decorative border accents & indicator strokes |

---

## 4. Typography & Micro-Typography

- **UI / Display:** `Plus Jakarta Sans` (`400`, `500`, `600`, `700`) — upright crisp contrast (no thin `100–300` weights, no gratuitous italic-uppercase headings).
- **Numeric / Mono:** `JetBrains Mono` (`400`, `500`)
  - `font-variant-numeric: tabular-nums` on **all** currency amounts, dates, counts, percentages.
  - `font-variant-numeric: tabular-nums slashed-zero` on IDs (`SLAK_8F3D2K`), ledger tags (`PAID ₹2,000`), and versions.
- **Wrapping & Measure:** `text-wrap: balance` on `h1, h2, h3`; `text-wrap: pretty` on `p`; body measure `max-w-[60ch]`; inverse leading (`1.1–1.2` display, `1.45–1.55` body, `1` single-line buttons).
- **Casing:** Sentence case for all UI controls, chips, and buttons. Reserve mono uppercase micro-labels (`10–11px`, `tracking-[0.14em]`) strictly for section eyebrows.
- **Micro-copy:** True ellipsis (`…`), `&nbsp;` to bind units (`14&nbsp;days`, `2&nbsp;h ago`), periods instead of em dashes in prose, `translate="no"` on `Slak`, `INR`, `UPI`, `DPDP`, `OCR`, and account IDs.

---

## 5. Concentric Radii, Shadows & Surface Physics

- **Concentric Formula:** `R_inner = max(0, R_outer - (padding + border))`
  - Hero / Pricing card: `rounded-[32px]` (`p-6` = `24px`) → inner pills `rounded-full` / nested box `rounded-[12px]`
  - Activity / List card: `rounded-[24px]` (`p-4` = `16px`) → merchant icon square `rounded-[10px]` (or `rounded-xl` `12px` inside `p-3`)
  - Sheet / Modal top: `rounded-t-[36px]` (`px-6` = `24px`) → primary CTA `rounded-[20px]`, segmented control `rounded-[16px]` (`p-1.5` = `6px`) → active tab `rounded-[10px]`
- **Directional Two-Layer Forest Shadows:**
  - Contact: `0 1px 2px rgba(4, 16, 10, 0.55)`
  - Ambient: `0 12px 32px -8px rgba(4, 16, 10, 0.65)`
- **Eased Multi-Stop Gradient + Grain:** 4-stop eased surface gradient interpolated `in oklab` + subtle `feTurbulence` grain overlay (`opacity: 0.03`) to prevent dark-mode banding.

---

## 6. Motion, Touch & Accessibility Tokens

- **Compositor-Only Transitions:** Only `transform`, `opacity`, `clip-path`. **Zero `transition-all`.**
- **Curves & Durations:**
  - `--ease-out-ui`: `cubic-bezier(0.23, 1, 0.32, 1)` (`180ms` hover/state, `120–150ms` exit)
  - `--ease-sheet`: `cubic-bezier(0.32, 0.72, 0, 1)` (`260ms` sheet enter)
  - `:active` press feedback: `transform: scale(0.97)` (`button`, interactive cards)
  - View Transitions: `fade-out 160ms ease-out`, `fade-in 200ms cubic-bezier(0.23, 1, 0.32, 1)` (never `ease-in`!).
- **Touch & Scroll:** `-webkit-tap-highlight-color: transparent`, `touch-action: manipulation`, `overscroll-behavior: contain` on scroll panes/modals, `@media (hover: hover)` around hover styles.
- **Reduced Motion:** `@media (prefers-reduced-motion: reduce)` collapses slides/pulses into gentle opacity crossfades.
- **Accessibility:** `:focus-visible` two-color ring (`#E8D949` outline + `#0D1F17` halo), `scroll-padding-top/bottom` (SC 2.4.11), `>= 44×44px` mobile hit targets (SC 2.5.8), skip-to-content link, `role="switch"` toggles, `role="dialog"` sheet, `role="status" aria-live="polite"` region, color + icon + text for every semantic status (SC 1.4.1), `>= 16px` mobile inputs.

---

## 7. Reusable Superdesign Components & Canonical Draft Links

| Component | ID | Version | Notes |
| :--- | :--- | :---: | :--- |
| `PageHeader` | `95322cf4-5470-46bf-9f04-f4f56f05be79` | v3 | Semantic `<button>` header (`48dp`), month selector, bell, offline `RM` SVG monogram |
| `NLPQuickBar` | `1d58a073-5026-4fe4-af7a-4d4ded6ae583` | v3 | Flow-safe `16px` quick input bar (`48dp` controls) above bottom nav |
| `BottomNavigation` | `5712b431-1bb6-4caa-af09-847454b97916` | v3 | 5-slot nav (`48dp` min width/height, `Pulse`/`Split`/`+` FAB/`Forecast`/`Privacy`) |

Canonical `BottomNavigation` URLs:
- `pulseHref`: `https://p.superdesign.dev/draft/4eb2ef74-26d2-4176-8331-677e23513435`
- `activityHref`: `https://p.superdesign.dev/draft/7fec2aef-9e5b-475a-8b3f-2a75c5e03248`
- `vaultHref`: `https://p.superdesign.dev/draft/f1351aba-a4a5-4b32-ae7f-f7349acbe65c`
- `privacyHref`: `https://p.superdesign.dev/draft/bdbeeae0-214b-4a2c-aa9b-0bd283f8f56d`
