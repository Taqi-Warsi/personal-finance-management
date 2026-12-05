# Design System — Online Personal Finance Management Platform (`FinTrack Pro`)

> **Methodology:** Structured FinTech SaaS design system following the UI UX Pro Max workflow (Product Category Reasoning → Token System → Component Hierarchy → Accessibility & Responsive Verification).

## 1. Product Category & Design Direction
- **Category:** Personal Finance / FinTech SaaS Platform (Multi-role: `USER`, `ADVISOR`, `ADMIN`)
- **Direction:** **Premium FinTech + Swiss Minimalism + Bento Dashboard**
- **Core Principles:** High-contrast financial legibility, strict tabular numeric alignment, restrained color usage (trustworthy deep navy + precision emerald), zero decorative clutter, and clear separation between primary creation, filtering, and destructive actions.

## 2. Visual Style
- Clean flat surfaces with hairline borders (`1px solid #E5EAF1`), subtle elevation on interactive cards, dark navy navigation rail (`#101B33`) anchoring the workspace, and a light neutral canvas (`#F4F7FB`) for sustained readability.
- **Anti-patterns avoided:** No neon colors, no purple/pink gradients, no heavy glassmorphism, no emoji icons, no excessive border radii, and no fabricated demo metrics.

## 3. Color Palette (CSS Custom Properties)
| Token | Hex | Usage |
|---|---|---|
| `--sidebar-bg` | `#101B33` | Sidebar rail & public header |
| `--sidebar-hover` | `#1A2947` | Sidebar link hover state |
| `--sidebar-active` | `#1E3256` | Active sidebar item surface |
| `--bg` | `#F4F7FB` | Page canvas |
| `--surface` | `#FFFFFF` | Cards, tables, auth panels, topbar |
| `--surface-subtle` | `#F8FAFC` | Table headers, subtle inset panels |
| `--emerald` | `#10B981` | Primary CTA, active indicator, progress fill |
| `--emerald-hover` | `#059669` | Primary hover & link accent |
| `--emerald-soft` | `#ECFDF5` | Success badge/alert background |
| `--emerald-text` | `#065F46` | High-contrast emerald text (WCAG AA+) |
| `--text` | `#172033` | Primary headings, body, monetary values |
| `--text-muted` | `#64748B` | Secondary labels, metadata, subtitles |
| `--border` | `#E5EAF1` | Hairline card, table, and input borders |
| `--danger` | `#EF4444` | Destructive actions & exceeded budget bars |
| `--danger-soft` | `#FEF2F2` | Error alert & danger badge surface |
| `--danger-text` | `#991B1B` | High-contrast error text |
| `--warning` | `#F59E0B` | Near-limit (>=80%) budget bar & edit state |
| `--warning-soft` | `#FFFBEB` | Warning alert & badge surface |
| `--warning-text` | `#92400E` | High-contrast warning text |

## 4. Typography Pairing
- **UI & Headings:** `-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif` (zero external CDN dependency for offline/intranet reliability).
- **Numeric / Financial Figures:** `font-variant-numeric: tabular-nums; font-feature-settings: "tnum" 1;` on all currency (`₹`), percentages, dates, and IDs.
- **Scale:** Page Title `20px` (700), Hero Title `30px` (700), Section Title `16px` (700), KPI Value `24px` (700), Body `14px` (400/500), Table Header `11px` uppercase (700), Meta `12px`.

## 5. Spacing Scale
- `4px` (`--sp-1`), `8px` (`--sp-2`), `12px` (`--sp-3`), `16px` (`--sp-4`), `20px` (`--sp-5`), `24px` (`--sp-6`), `32px` (`--sp-8`).
- Card padding: `20px 22px`. Workspace container max-width: `1280px`.

## 6. Border Radius System
- Inputs, buttons, alerts, nav items: `6px` (`--radius-sm`)
- Cards, KPI panels, auth cards: `10px` (`--radius`)
- Hero banner: `12px` (`--radius-lg`)
- Status badges & role pills: `999px` (pill)

## 7. Shadows & Elevation
- Resting cards: `--shadow-sm: 0 1px 2px rgba(16, 27, 51, 0.04)`
- Hover / Auth / Hero: `--shadow-md: 0 4px 16px rgba(16, 27, 51, 0.07)`

## 8. Icon System
- Uniform inline SVG stroke icons (`16px` in buttons/nav, `18px` in cards/alerts), `stroke="currentColor"`, `stroke-width="1.75"`, `stroke-linecap="round"`, `stroke-linejoin="round"`, `aria-hidden="true"`. Zero emojis.

## 9. Button Hierarchy
- **Primary (`.btn-primary`):** Solid emerald `#10B981`, white text (`#FFFFFF`), `38px` standard height.
- **Secondary (`.btn-secondary`):** White surface, `#E5EAF1` border, `#172033` text.
- **Danger (`.btn-danger`):** Soft red `#FEF2F2` with `#FECACA` border and `#991B1B` text; fills `#EF4444` on hover.
- **Small (`.btn-sm`):** `30px` height for inline table actions and filters.
- **Disabled / Loading:** Reduced opacity (`0.6`), `cursor: not-allowed`, prevents double submission.

## 10. Form Design
- Explicit `<label for="...">` above every input.
- Consistent `38px` input height, `#FFFFFF` background, `1px solid #E5EAF1`, emerald focus ring (`0 0 0 3px rgba(16, 185, 129, 0.16)`).
- Validation errors rendered via `role="alert"` banners and preserved form field values.
- Password visibility toggle on authentication forms.

## 11. Table Design
- Wrapped in `.table-wrap` (`overflow-x: auto`) for mobile safety.
- `#F8FAFC` uppercase `11px` header, `12px 14px` cell padding, subtle row hover `#F8FAFC`, right/tabular alignment for financial amounts.

## 12. Dashboard Layout
- **Authenticated:** Fixed/sticky `256px` dark navy sidebar + sticky `64px` topbar (title, subtitle, role badge, mobile drawer trigger) + Bento KPI row + structured workspace cards.
- **Public:** Dark navy top header + hero banner + 3-column Bento capability grid + structured footer.

## 13. Chart & Data Visualization Rules
- Visualizations appear **only** when real backend data exists (budget utilization bars on `/user/budgets` & `/user/reports`; proportional category spend bars on `/user/reports`; goal progress bars on `/user/goals`).
- Never fabricate data; always show exact `₹` values and percentages alongside visual bars.

## 14. Responsive Behavior
- Tested breakpoints: `375px` (mobile), `768px` (tablet), `1024px` (laptop), `1440px` (desktop).
- At `<= 960px`, sidebar collapses into an off-canvas drawer with backdrop overlay; grids stack cleanly without horizontal page overflow.

## 15. Interaction & Motion Rules
- Subtle `150ms` ease transitions for hover/focus states.
- Confirmation prompt (`data-confirm`) on destructive delete forms.
- Full `@media (prefers-reduced-motion: reduce)` support disabling transitions and transforms.

## 16. Accessibility Requirements
- Skip-to-main-content link (`.skip-link`) on every page.
- Visible `:focus-visible` ring on all links, buttons, inputs, and selects.
- Status never communicated by color alone (every badge/bar includes text labels).
- Semantic landmarks (`<header>`, `<aside>`, `<nav>`, `<main>`, `<footer>`, `aria-label`, `aria-labelledby`, `role="alert"`, `role="status"`).
