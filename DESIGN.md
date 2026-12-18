# ECOM Design System

**Direction:** Clean Modern Editorial Storefront — crisp typography, generous whitespace, warm neutral surfaces.  
**Mode:** Operate (commerce discovery, cart management, and inventory forms).  
**Source of truth:** [`Ecom-Frontend/src/App.css`](Ecom-Frontend/src/App.css), [`Ecom-Frontend/src/index.css`](Ecom-Frontend/src/index.css), [`Ecom-Frontend/index.html`](Ecom-Frontend/index.html).

---

## Color Palette

Both themes are composed independently rather than mechanically inverted. Primary editorial surfaces stay warm and neutral, while a single botanical forest accent anchors primary calls to action and interactive focus rings.

### Light Theme (`:root`, `.light-theme`)

| Token | Value | Role |
|---|---|---|
| `--bg-canvas` | `#f7f5f0` | Warm stone page canvas |
| `--bg-surface` | `#ffffff` | Cards, forms, panels, inputs |
| `--bg-surface-subtle` | `#efece5` | Image wells, summary blocks, hover pills |
| `--bg-surface-hover` | `#e7e2d8` | Hover fill for subtle controls |
| `--bg-nav` | `rgba(247, 245, 240, 0.96)` | Fixed header surface |
| `--text-primary` | `#191815` | Headings, body copy, prices |
| `--text-secondary` | `#5b574f` | Subtitles, descriptions, nav links |
| `--text-muted` | `#635e55` | Brand labels, placeholders, metadata labels |
| `--border-subtle` | `#e4dfd5` | Card hairlines, dividers, input borders |
| `--border-strong` | `#c8c0b3` | Secondary button borders, hover borders |
| `--accent` | `#1b4332` | Primary CTAs, caret, text selection |
| `--accent-hover` | `#143326` | Primary button hover state |
| `--accent-ink` | `#ffffff` | Text on `--accent` |
| `--accent-soft` | `#e6efea` | Admin/selected category badges |
| `--accent-soft-ink` | `#163829` | Text on `--accent-soft` |
| `--danger` / `--danger-soft` | `#b42318` / `#fef3f2` | Validation, 403/409/401 alerts, delete |
| `--warning` / `--warning-soft` | `#92400e` / `#fef3c7` | Warning status indicators |
| `--success` / `--success-soft` | `#166534` / `#dcfce7` | In-stock indicators |

### Dark Theme (`.dark-theme`)

| Token | Value | Role |
|---|---|---|
| `--bg-canvas` | `#141311` | Warm deep obsidian canvas |
| `--bg-surface` | `#1d1b18` | Cards, forms, panels, inputs |
| `--bg-surface-subtle` | `#26231f` | Image wells, fact blocks, user pill |
| `--bg-surface-hover` | `#302c27` | Subtle hover fill |
| `--bg-nav` | `rgba(20, 19, 17, 0.96)` | Fixed header surface |
| `--text-primary` | `#f3efe8` | Warm alabaster headings and prices |
| `--text-secondary` | `#bcb6aa` | Subtitles and descriptions |
| `--text-muted` | `#a39c90` | Captions and placeholders |
| `--border-subtle` | `#2f2c26` | Card hairlines and dividers |
| `--border-strong` | `#474139` | Focus/hover borders |
| `--accent` | `#6ee7b7` | High-contrast dark-mode accent |
| `--accent-hover` | `#86efac` | Hover state |
| `--accent-ink` | `#0c241a` | Ink on `--accent` |
| `--accent-soft` | `#1b3026` | Soft dark accent surface |
| `--accent-soft-ink` | `#a7f3d0` | Ink on `--accent-soft` |
| `--danger` / `--danger-soft` | `#f87171` / `#35191a` | Dark alert & delete states |

---

## Typography

- **Primary Font Stack (`--font-sans`):** `"Public Sans", -apple-system, BlinkMacSystemFont, "Segoe UI", Helvetica, Arial, sans-serif` (loaded from Google Fonts weights `400`, `500`, `600`, `700` in `index.html`).
- **Headings:** `letter-spacing: -0.025em`, `text-wrap: balance`, crisp responsive scale (`clamp(1.75rem, 2.5vw, 2.35rem)` catalog heading, `clamp(1.65rem, 2.4vw, 2.15rem)` product detail title, `1.6rem` form card titles).
- **Body & Descriptions:** `text-wrap: pretty`, `max-width: 60ch`–`65ch`; light theme `line-height: 1.55`, dark theme compensated `line-height: 1.62` and `letter-spacing: 0.01em`.
- **Numeric Figures:** `.tabular-nums`, prices, cart line quantities, stock counts, and item counters enforce `font-variant-numeric: tabular-nums`.

---

## Layout, Spacing & Elevation

- **Container & Rhythm:** `.editorial-container` centers content up to `1320px` with `24px` desktop gutters (`16px` mobile). Spacing follows a `4px` base rhythm (`6px`, `8px`, `12px`, `16px`, `24px`, `28px`, `32px`, `40px`, `64px`).
- **Storefront Grid (`Home.jsx`):** Responsive CSS grid `repeat(auto-fill, minmax(276px, 1fr))` with `24px` gaps and `4:3` product media wells.
- **Product Detail (`Product.jsx`):** Balanced two-column grid (`1.05fr / 1fr`, `40px` gap) collapsing cleanly to single column below `992px`.
- **Cart (`Cart.jsx`):** Two-column split (`1fr` item rows + `340px` sticky summary card).
- **Auth & Admin Forms (`Login.jsx`, `Register.jsx`, `AddProduct.jsx`, `UpdateProduct.jsx`, `ProtectedRoute.jsx`):** Centered flow cards (`.form-card-auth` at `440px`, `.form-card-wide` at `780px`), avoiding absolute viewport centering overlays.
- **Shape & Elevation:** Single-surface hairline elevation (`1px solid var(--border-subtle)`) with `14px` card radius (`--radius-card`), `10px` button/panel radius (`--radius-md`), `8px` input radius (`--radius-sm`), and pill radii (`999px`) on badges, search bar, and quantity steppers.

---

## Interactive States & Accessibility

- **Focus:** Universal `:focus-visible` ring (`--focus-ring`) using a `3px` semi-transparent accent halo plus border highlight on inputs.
- **Browser Surfaces:** Custom `::selection`, `caret-color: var(--accent)`, styled scrollbars, and `color-scheme: light | dark`.
- **Reduced Motion:** `@media (prefers-reduced-motion: reduce)` collapses transitions and skeleton pulse animations.
- **Icons:** Bootstrap Icons (`bi-*`) used across search, cart, theme switcher, quantity steppers, and admin actions.
