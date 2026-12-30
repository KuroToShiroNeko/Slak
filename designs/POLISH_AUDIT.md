# Slak — MVP Polish Audit Report (Passes 1–8)

- **Audit Standard:** `mvp-polish-audit` (all 8 passes executed sequentially & atomically)
- **Scope:** `.superdesign/design-system.md` + all 5 Superdesign drafts in `designs/`
- **Superdesign Sync:** All 5 drafts re-imported cleanly via `import-design-draft --into` (0 warnings, 0 credits spent)

---

## Pass 1: Layout, Geometry & Optical Alignment

- **Fixed:** `all drafts` - `[Full Screens in svh/dvh]` `h-screen` / `min-h-screen` (`100vh`) causes mobile address-bar jumps -> Replaced with `h-[100dvh]` on fixed app shells (`pulse-home`, `smart-input`, `flow-forecast`, `profile`) and `min-h-[100svh]` on `nav-perf-update`.
- **Fixed:** `all drafts` - `[Safe Area Insets]` Missing `viewport-fit=cover` and hardcoded `pt-14` / `pb-[34px]` -> Added `viewport-fit=cover` and `env(safe-area-inset-top/bottom)` padding.
- **Fixed:** `nav-perf-update.html` - `[Nothing Scrolls Sideways]` Fixed `width: 375px` `.mobile-frame` overflows narrow phones -> Changed to `w-full max-w-[375px]`.
- **Fixed:** `pulse-home.html`, `smart-input.html`, `flow-forecast.html`, `profile.html` - `[Concentric Nested Border Radius]` Uniform/unmatched inner radii -> Applied `R_inner = max(0, R_outer - padding)` (`32→12` icon tiles, `24→12` row icons, `16 - 6 = 10px` segmented tab control, `36→20px` sheet CTA).
- **Fixed:** `all drafts` - `[Flex/Grid Child Overflow & Icon Squish]` Missing `min-w-0` / `shrink-0` on flex children and badges -> Added `min-w-0` on all text containers and `shrink-0` on all icons, avatars, pills, and currency values.
- **Fixed:** `all drafts` - `[Buttons on One Line]` Added `whitespace-nowrap` on button labels, chips, and badges so labels never wrap to two lines.

## Pass 2: Surfaces, Color, Shadows & Anti-AI-Slop

- **Fixed:** `.superdesign/design-system.md` & `all drafts` - `[Token Discipline]` Inline hex literals scattered everywhere -> Centralized `:root` CSS custom properties across every draft.
- **Fixed:** `all drafts` - `[All Shades Share One Hue]` Off-hue cool slate `#64748B` (also `2.63:1` FAIL AA!) and cool whites/neutral `bg-white/5` -> Unified to forest-tinted `#9DB4A0` (`5.64:1`), `#B8CBB8` (`7.31:1`, APCA `Lc -65.9`), and `#EBF2EC` (`10.98:1`, APCA `Lc -91.9`).
- **Fixed:** `all drafts` - `[WCAG 2.2 AA & APCA Contrast]` On `#1A3A28`, `#EF4444` (`3.32:1` FAIL), `#FF5C5C` (`4.13:1` FAIL), `#A8B8A8` (`Lc -55.4`), and `#22C55E` (`Lc -51.6`) missed targets; low-opacity `opacity-40/50/60` and `red-500/60` dropped contrast further -> Replaced with `#FCA5A5` (`6.59:1`, `Lc -60.4`), `#FF7A7A` (`4.95:1` accent borders), `#4ADE80` (`7.17:1`, `Lc -65.3`), `#B8CBB8` (`7.31:1`, `Lc -65.9`), and removed contrast-killing opacity classes.
- **Fixed:** `all drafts` - `[Layered Directional Shadows & Eased Gradients]` Flat single-layer `rgba(0,0,0,0.4)` shadow and abrupt 2-stop card gradients -> Upgraded to 2-layer forest-tinted directional shadow (`rgba(4,16,10,...)`) + 4-stop eased `in oklab` gradient + subtle `feTurbulence` grain overlay (`opacity: 0.03`) to prevent dark-mode banding.
- **Fixed:** `all drafts` - `[Browser Chrome Dark Mode]` Missing `color-scheme: dark`, `theme-color`, and `::selection` -> Added across all 5 drafts.
- **Fixed:** `smart-input.html` - `[Defect & PRD Accuracy]` Stray `",` syntax bug at line 161 removed; split math bug (`3 friends • ₹400 ea.` vs `Log ₹300 Net Spend`) fixed to `4 people · ₹300 each` + added **True Net-Spend breakdown** (`₹300` personal food + `+₹900` receivable IOU).
- **Fixed:** `profile.html` - `[Persona & PRD Alignment]` Replaced `Daniel Park` / `iPhone 15 Pro · iOS 17.3` / `2024` dates with Android-first Indian persona (`Rohan Mehta`, `OnePlus 13R · Android 16`, `Pixel Tablet · Web Vault`, `Jan 15, 2026`), real `UPI` handle, DPDP 18+ / zero `READ_SMS` compliance banner, and local-ledger delete wording.
- **Fixed:** `nav-perf-update.html` - `[Anti-AI-Slop & Pricing Accuracy]` Centered hype header -> left-aligned editorial header; removed italic-uppercase headings, AI clichés (`"Nature-First Privacy"`, `"Unlock the nature of true privacy"`), stale `2024` dates, hidden duplicate DOM stubs, and updated Screen 10 to exact PRD pricing (`₹79/mo`, `₹599/yr`, `₹1,499` early-bird lifetime).
- **Fixed:** `profile.html`, `pulse-home.html`, `flow-forecast.html` - `[Consistent Navigation]` Unified `BottomNavigation` hrefs across all drafts (eliminated `profile.html` pointing to showcase board `f8fd7b1e`).

## Pass 3: Typography & Micro-Typography

- **Fixed:** `all drafts` - `[Slashed Zeros & Tabular Numbers]` Applied `tabular-nums` to all currency/dates/counts and `slashed-zero` (`.mono-id`) to IDs (`SLAK_8F3D2K`, `Paid ₹2,000`, `rohanmehta@okaxis`).
- **Fixed:** `all drafts` - `[Balanced Headings, Pretty Body & Measure]` Added `text-wrap: balance` on `h1–h4`, `text-wrap: pretty` on `p`, `max-w-[52ch–60ch]` measure limits, and inverse leading.
- **Fixed:** `all drafts` - `[Optical Sizing & Font Smoothing]` Added `font-optical-sizing: auto` and dark-mode `-webkit-font-smoothing: antialiased`.
- **Fixed:** `all drafts` - `[Micro-Typography & Casing]` Replaced straight dots/em dashes/uppercase shouting buttons with sentence-case UI labels, `−` true minus sign, `&nbsp;` unit binding (`14&nbsp;days`, `2&nbsp;h ago`, `60&nbsp;s`), and `translate="no"` on `Slak`, `INR`, `UPI`, `DPDP`, `OCR`, `IOU`, `PII`, `READ_SMS`, and `SLAK_8F3D2K`.

## Pass 4: Motion, Micro-Interactions, Touch & Scroll

- **Fixed:** `all drafts` - `[Compositor-Only Motion]` Eliminated every `transition-all` / `transition: all` -> Replaced with `transform` + `opacity` using `--ease-out-ui: cubic-bezier(0.23, 1, 0.32, 1)` (`180ms`) and `--ease-sheet: cubic-bezier(0.32, 0.72, 0, 1)` (`260ms`).
- **Fixed:** `pulse-home.html`, `flow-forecast.html`, `profile.html` - `[Easing Discipline]` View Transition `fade-in` used `ease-in` (banned) -> Changed to `cubic-bezier(0.23, 1, 0.32, 1)` (`160ms` out / `220ms` in).
- **Fixed:** `all drafts` - `[Hover, Tap & Scroll Ergonomics]` Wrapped hovers in `@media (hover: hover)`, added `touch-action: manipulation` (`pan-x` on participant strip), `-webkit-tap-highlight-color: rgba(0,0,0,0)`, `:active { transform: scale(0.97) }`, and `overscroll-behavior: contain`.
- **Fixed:** `pulse-home.html`, `flow-forecast.html`, `nav-perf-update.html` - `[SVG Origin Hygiene]` Wrapped pulsing SVG circles in `<g>` with `transform-box: fill-box; transform-origin: center;`.
- **Fixed:** `all drafts` - `[Reduced Motion]` Added `@media (prefers-reduced-motion: reduce)` across all 5 drafts.

## Pass 5: Accessibility (WCAG 2.2 AA) & Semantic Structure

- **Fixed:** `all drafts` - `[Focus Ring]` Replaced missing/naked focus styles with two-color `:focus-visible` ring (`#E8D949` outline + `#0D1F17` halo).
- **Fixed:** `all drafts` - `[Focus Not Obscured]` Added `scroll-padding-top` and `scroll-padding-bottom` on scrollable `<main>` regions.
- **Fixed:** `all drafts` - `[Skip Link & Landmarks]` Added skip-to-content link, `<main id="main-content" tabindex="-1">`, sibling `<header>` / `<main>` / `<footer>`, and `role="status" aria-live="polite" aria-atomic="true"`.
- **Fixed:** `all drafts` - `[Urgency in Words (SC 1.4.1)]` Paired every color signal with explicit icons and plain-text labels (`Steady pace`, `Owed to you`, `You owe`, `Faster pace`, `Dining pace alert (+22%)`).
- **Fixed:** `all drafts` - `[Target Size Minimum (SC 2.5.8)]` Enforced `min-w-[44px] min-h-[44px]` on all buttons, icon actions, copy buttons, nav links, tabs, and toggle switches.
- **Fixed:** `profile.html` - `[Semantic Toggles]` Converted inert `<div>` toggle pills into `<button type="button" role="switch" aria-checked="..." aria-labelledby="...">`.
- **Fixed:** `smart-input.html` - `[Dialog & Tablist Semantics]` Converted modal sheet into `<section role="dialog" aria-modal="true">` and split selector into `role="tablist"` / `role="tab"`.
- **Fixed:** `pulse-home.html`, `flow-forecast.html`, `nav-perf-update.html` - `[Accessible SVG & Icons]` Added `<title>` / `<desc>` on charts, `role="progressbar"` on sinking fund bar, `aria-hidden="true"` on decorative Iconify icons.

## Pass 6: Form UX & Mobile Input Ergonomics

- **Fixed:** `smart-input.html` - `[iOS Auto-Zoom & Form Semantics]` Replaced static parsed text `<p>` with an accessible `<form>`, `<label class="sr-only">`, and `<input>` at `font-size: 16px` with `autocomplete="off"`, `spellcheck="false"`, `enterkeyhint="done"`, and `#E8D949` `caret-color`.

## Pass 7: State Resilience, Edge Cases & Performance Budgets

- **Fixed:** `pulse-home.html` - `[Retention & Status States]` Added `Local-only · Saved` privacy status badge and realistic 1-tap pending `UPI` alert strip (`₹180 at Chai Point` · `1 alert merged` · `Log food` / `Split bill` / `Ignore`).
- **Fixed:** `all drafts` - `[Extreme UGC & CLS Resilience]` Added `truncate` + `min-w-0` + `overflow-wrap: anywhere` on long strings and explicit `width` + `height` + `alt` on every `<img>`.

## Pass 8: Shipping, SEO, Head Hygiene & Media

- **Fixed:** `all drafts` - `[Meta & Social Tags]` Added `<meta name="description">`, `og:title`, `og:description`, `og:type`, `twitter:card`, `theme-color`, `color-scheme`, and `viewport-fit=cover`.
- **Fixed:** `nav-perf-update.html` - `[LCP & Lazy Images]` Added `loading="lazy"` on below-the-fold avatars and meaningful `alt` text on all previously missing avatar images.

## Needs Input / Asset Missing

- **Brand Logo Asset:** No custom SVG logo uploaded to Superdesign Brand Assets yet (`list-brand-assets` is empty); drafts currently use `lucide:leaf`.
- **Shipping Web Assets (when launching Waitlist / Guest Web Link):** Real `1200×630` OG image (`og:image` absolute `https://` URL, `< 300 KB`), favicon, `apple-touch-icon`, `manifest.webmanifest`, `robots.txt`, and `sitemap.xml`.
- **Live Browser Render Verification (Round 2 Completed):** All 5 updated drafts (`v3`/`v5`) and all 3 reusable components (`v2`) were audited and re-verified live at `375×812` and `1280×800` with zero console errors, zero horizontal overflow, and zero overlaps.

---

## Round 2: Deep Static + Live Browser Pixel Fault Audit & Fixes

Every fault uncovered by `deep_audit.js` and live browser inspection of the rendered pages was fixed in strict order (shared components first, then each screen), re-imported into Superdesign (0 credits spent, 0 warnings), and live-verified:

### Shared Reusable Components (`v1` → `v2`)
- **Fixed:** `components/page-header.html` - `[Touch Targets & Semantics]` `<div class="cursor-pointer">` controls (`20px`, `20px`, `36px`) and `opacity-50` bell -> Upgraded to semantic `<button type="button">` (`107×44px` month selector, `44×44px` bell, `44×44px` profile link), `#B8CBB8` bell icon, `width`/`height`/`alt` on avatar, and `seed=Rohan` default.
- **Fixed:** `components/nlp-quick-bar.html` - `[Occlusion & Overlap Blocker]` `absolute bottom-8` occluded `NLPQuickBar` behind `BottomNavigation` on Pulse Home and overlapped nav icons on Showcase Board card 01; `14px` `<input>` (`20px` tall) and bare `20px` icons -> Refactored to flow-safe sibling layout sitting flush above `BottomNavigation` (`0px` overlap), `16px` `min-h-[44px]` input with `<label class="sr-only">`, and `44×44px` `+` link & receipt scan button.
- **Fixed:** `components/bottom-navigation.html` - `[Double Border, Bottom Gap & Center Hole]` `40×40px` unlabeled links, awkward empty `w-6` spacer, duplicate `border-t`, `12–16px` dark bottom gap, and subdomain draft links -> Upgraded to 5-slot grid (`Pulse`, `Split`, `48×48px` `#E8D949` `+` FAB, `Forecast`, `Privacy`), `48px`-tall labeled tabs with `aria-current="page"`, single top border + `env(safe-area-inset-bottom)` owned by `<nav>`, and canonical `https://p.superdesign.dev/draft/...` links.

### Screen-by-Screen Deep Fixes (`v2`/`v4` → `v3`/`v5`)
- **Fixed:** `smart-input.html` - `[Brittle Offset / Overlap]` `bottom-[76px]` tucked sheet `16.8px` behind `BottomNavigation`; `bg-[#0D1F17]/12` and `bg-[#07130D]/72` invalid Tailwind v3 opacity modifiers failed to render; `opacity-85` on CTA sublabel; `<input>` only `22px` tall; empty `PageHeader` attributes + `seed=Daniel`; missing `aria-hidden` on `sparkles` & `arrow-right` -> Moved sheet into normal flex flow (`0px` overlap, `0px` gap), replaced `/12` → `/15` & `/72` → `/70`, replaced `opacity-85` → `#1A3A28`, set `min-h-[44px]` on input, restored proper `PageHeader` (`Rohan`, `Dec 2026`), wrapped `You (UPI)` span cleanly, added `aria-hidden="true"`.
- **Fixed:** `profile.html` - `[Invalid Tailwind v3 /12 & Awkward Wrapping]` `bg-[#4ADE80]/12` and `bg-[#FF7A7A]/12` rendered transparent; `"Active now · Android 16"` and `"Last seen 3 h ago · Web Vault"` broke mid-bullet; missing `aria-hidden` on `smartphone` & `tablet` -> Changed `/12` → `/15` (rich tinted fills verified live), split device status into clean 2-line hierarchy (`Active now` / `Android 16`, `Last seen 3 h ago` / `Web Vault`), wrapped `Slak Pro · Annual` span cleanly, added `aria-hidden="true"`, removed duplicate footer border/padding.
- **Fixed:** `pulse-home.html` - `[Occlusion, Contrast & SVG Clip]` `NLPQuickBar` hidden behind `BottomNavigation`; Swiggy icon `#D9650E` (`3.17:1` on `#EBF2EC`); missing `overflow-visible` on Hero SVG; `border-l-[3px]` corner tip bleed on Net Spend cards -> Switched to flow-safe sibling layout (`0px` overlap), darkened Swiggy icon to `#A94705` (`5.14:1`), added `overflow-visible` + HTML/CSS circular pulsing dot, converted Net Spend stripes to inset `w-1 rounded-full` bars, wrapped `UPI detected` span cleanly, updated canonical links.
- **Fixed:** `flow-forecast.html` - `[Corner Bleed, Oval Dot & Icons]` `border-l-[3px]` tips bled past `24px` corners; SVG circle stretched slightly on wide ratios; missing `aria-hidden` on `flame` & `repeat` -> Replaced with inset `w-1 rounded-full` accent bars, HTML/CSS circular pulsing dot at `(96%, 15%)`, added `aria-hidden="true"`, removed duplicate footer border/padding, updated canonical links.
- **Fixed:** `nav-perf-update.html` - `[Overlap, Oval Dot, Flex Gap & Tap Targets]` Card `01 · Pulse` `NLPQuickBar` overlapped `BottomNavigation`; Card `06` endpoint dot squished into an oval; Card `10` flex-gap double spacing around `OCR`; `"Full screen"` links `60.9×16px`; Swiggy `#D9650E`; `border-l-[3px]` corner bleed; missing `aria-hidden` on `flame` & `repeat` -> Fixed all 7 defects and verified live at both `375×812` and `1280×800` (`"Full screen"` links now `76.88×44px`).

### Round 2 Verification Summary
- `verify_polish.js`: **`TOTAL ISSUES: 0`**
- `deep_audit.js`: **`TOTAL DEEP FAULTS FOUND: 0`**
- **Live Browser (`375×812` all 5 + `1280×800` Showcase):** **PASS on all 5 pages** — `0` console errors, `0` horizontal overflow, `0px` component overlap, all interactive touch targets `>= 44px`, all Tailwind `/15` tinted surfaces rendered, all pulsing dots circular.

