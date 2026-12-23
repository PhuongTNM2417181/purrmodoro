# Purrmodoro UI Guidelines & Design Tokens (`001-core-architecture`)

> **Status**: Drafted on `spec/001-core-architecture` (Issue `#2`)  
> **Scope**: Shared visual tokens, typography, spacing, navigation shell, screen layouts (Wireframe v2), shared components, and pixel-art/animation rules for all MVP features (`002`–`005`).  
> **Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)

---

## 1. Visual Direction & Language

- **Theme Concept**: **Cozy Cat Cafe × Retro Pixel Art** — Warm Cream paper backdrop in Light Mode and **Espresso Night Mode** for Dark Mode, paired with clean surface cards, tactile espresso typography, and crisp pixel-art sprites.
- **Dual-Theme Support**: `PurrmodoroTheme` exposes semantic color tokens for both **Warm Cream Light Mode** and **Espresso Night Dark Mode** so screens adapt seamlessly to system theme or user preference without hardcoded colors in `feature/`.
- **UI Copy Language**: **English** for all UI labels, buttons, badges, and dialogs, paired with fonts that fully support **Vietnamese diacritics** (e.g., for user-created Task titles, Tags, and Cat names if localized).
- **Surface & Elevation Language (Smooth Rounded 2D Bottom-Ledge)**:
  - **Zero Blur Shadows**: `0.dp` Material drop shadow elevation across all cards, buttons, and HUD pills.
  - **Smooth Rounded Continuous Borders**: All UI chrome (buttons, cards, HP bar frames, HUD pills, rarity badges, segmented tabs, and bottom dock) uses continuous smooth `RoundedCornerShape` borders — **never** jagged/notched pixelated borders. Pixel art is reserved for sprites, icons (`FilterQuality.None`), and `Silkscreen` display typography.
  - **Tactile 2D Bottom-Ledge**: Interactive surfaces (`PurrButton`, `RetroHudPill`, `RetroMenuButton`, `PurrSegmentedTabs`, Bottom Dock, and emphasized `PurrCard`) pair a crisp `1.5.dp`–`2.dp` `InkBorder` stroke with a solid `2.dp`–`4.dp` rounded bottom ledge in `InkBorder` (or `SurfaceLedge` in Dark Mode) that depresses on press. Default list cards use `1.dp`–`1.5.dp` `Border` with an optional subtle ledge.
- **Edge-to-Edge & System Insets (`targetSdk = 37`)**:
  - The Home (`Cafe`) tab renders its pixel top-down cafe background **full-bleed** across the entire tab viewport behind floating HUD controls.
  - All floating top HUD elements on `Cafe` MUST apply `statusBarsPadding()` and `displayCutoutPadding()`; the Bottom Navigation Bar and sticky bottom action bars MUST apply `navigationBarsPadding()`.
- **Accessibility Touch Targets**: Every interactive icon button, checkbox, dismiss `×` button, and HUD pill MUST maintain a minimum `48.dp × 48.dp` touch target (using padding/hit-slop if the visual icon is smaller).

---

## 2. Design Tokens — Color Palette (`core/theme/Color.kt`)

All colors MUST be defined in `core/theme/Color.kt` and exposed via `PurrmodoroTheme`. **Hardcoding `Color(0x...)` inside `feature/` is prohibited.**

### 2.1 Core Palette (Light Mode — Warm Cream × Dusty Rose)

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `Background` | `#FAF7F2` | Default screen background (`Tasks`, `Stats`, `Focus Session`) |
| `Surface` | `#FFFDF9` | Card backgrounds, modal sheets, Top App Bar, Outline buttons, HUD value surface (`95%` alpha over Cafe) |
| `SurfaceSubtle` | `#EFE8DC` | Subtle containers, Bottom Dock base, inactive pill tracks, filter chips, daily cap banner, HP bar track |
| `Border` | `#D8CCC0` | Default `1.dp`–`1.5.dp` dividers, subtle card borders, input outlines |
| `InkBorder` | `#2D231E` | Crisp `1.5.dp`–`2.dp` continuous outlines & 2D tactile bottom ledges for buttons, HUD pills, segmented tabs, and dock |
| `SurfaceLedge` | `#2D231E` | Solid 2D bottom-ledge fill under buttons, HUD pills, and emphasized cards |
| `Primary` | `#B86B77` | Dusty Rose — Primary CTAs (`FOCUS NOW`, `START FOCUS`), active segmented tab, elevated `Cafe` center dock button, active chart stroke & gradient base |
| `Secondary` | `#688255` | Matcha Olive — Positive/completed indicators (`✓ Eligible +20 coin`, `CURE` / heal actions, healthy HP bar segments `>50%`) |
| `AccentCoin` | `#E2B455` | Honey Gold — `Fish Coin` badge accent, `MENU` HUD button fill, coin reward highlights, mid HP segments (`26%–50%`) |
| `ErrorSick` | `#C94F42` | Warm Brick Red — `SICK` badges, `OVERDUE` badges, `GIVE UP` danger button, low HP segments (`<= 25%`), `MENU` notification dot |
| `HudStreak` | `#E8853D` | Warm Flame Orange — Left icon-block fill on the Streak `RetroHudPill` |
| `TextPrimary` | `#2D231E` | Primary headings, timer digits, body text, strong outlines |

> **Contrast Note**: `TextSecondary` (`#7A6A5F`) on `SurfaceSubtle` (`#EFE8DC`) sits near the 4.3:1 boundary; avoid placing tiny/low-weight `TextSecondary` captions on `SurfaceSubtle` surfaces—use `TextPrimary` when small labels need crisp legibility.

### 2.2 Supporting Semantic Tokens (Light Mode)

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `TextSecondary` | `#7A6A5F` | Captions, timestamps, inactive tab labels, helper notes (`0/25m`) |
| `OnPrimary` | `#FFFDF9` | Text/icons on `Primary`, `Secondary`, and `ErrorSick` buttons |
| `OnAccent` | `#2D231E` | Text/icons on `AccentCoin` (`MENU` button, gold highlights) |
| `Scrim` | `#2D231E` (`50%` alpha) | Modal/bottom-sheet backdrop scrim |
| `SickCatTint` | `#4B3F8F` | **Blue-Violet** color filter applied programmatically to `SICK` cat sprites across all poses/reactions (`IDLE_SIT`, `IDLE_LIE`, `HISS`) — MUST use translucent `BlendMode.SrcAtop` (`35%–45%` alpha) or `BlendMode.Modulate`, never default `BlendMode.SrcIn`, so pixel-art facial features and outlines remain clearly visible without duplicating tinted PNGs |

### 2.3 Cat Rarity Tokens (Light Mode)

Harmonized with the warm cafe palette for `Catdex` cards, `RarityBadge`, and `Gacha` result modals:

| Token Name | Hex | Background Tint (`Bg`) | Rarity |
| :--- | :--- | :--- | :--- |
| `RarityBasic` | `#7A6A5F` | `RarityBasicBg = #EFE8DC` | `BASIC` (1 cat) |
| `RarityEpic` | `#7B61B8` | `RarityEpicBg = #ECE5F8` | `EPIC` (1 cat) |
| `RarityLegendary` | `#C98A1A` | `RarityLegendaryBg = #FBF0D3` | `LEGENDARY` (1 cat) |

### 2.4 Dark Mode Palette (Espresso Night Mode)

Designed for comfortable late-night study sessions while preserving the cozy cafe identity and 2D bottom-ledge depth. `PurrmodoroTheme` switches Light/Dark seamlessly via the same semantic token names (`feature/` never hardcodes theme branches):

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `Background` | `#231B18` | Espresso dark screen background (`Tasks`, `Stats`, `Focus Session`) |
| `Surface` | `#312622` | Card backgrounds, modal sheets, Top App Bar, Outline buttons, HUD value surface (`92%` alpha over Cafe) |
| `SurfaceSubtle` | `#3E312B` | Subtle containers, Bottom Dock base, inactive pill tracks, filter chips, daily cap banner, HP bar track |
| `Border` | `#4D3F37` | Default `1.dp`–`1.5.dp` dividers, subtle card borders, input outlines |
| `InkBorder` | `#0F0B0A` | Deep espresso continuous `1.5.dp`–`2.dp` outline unified with `SurfaceLedge` |
| `SurfaceLedge` | `#0F0B0A` | Deep espresso solid 2D bottom-ledge fill under buttons, HUD pills, and dock |
| `Primary` | `#D68894` | Dusty Rose (lightened for dark contrast) — Primary CTAs, active tabs, center `Cafe` dock button |
| `Secondary` | `#85A36E` | Matcha Olive (lightened) — Positive/completed indicators, cure/heal feedback, healthy HP bar segments |
| `AccentCoin` | `#F0C466` | Honey Gold — `Fish Coin` badge accent, `MENU` button, mid HP segments |
| `ErrorSick` | `#E36D60` | Warm Brick Red — `SICK`/`OVERDUE` badges, `GIVE UP`, low HP segments (`<= 25%`) |
| `HudStreak` | `#F29A52` | Warm Flame Orange — Streak HUD icon-block fill |
| `TextPrimary` | `#F5EDE6` | Primary headings, timer digits, body text |
| `TextSecondary` | `#B5A59A` | Captions, timestamps, inactive tab labels, helper notes |
| `OnPrimary` | `#1A1412` | High-contrast text/icons on `Primary`, `Secondary`, and `ErrorSick` buttons |
| `OnAccent` | `#1A1412` | High-contrast text/icons on `AccentCoin` highlights |
| `Scrim` | `#000000` (`65%` alpha) | Modal/bottom-sheet backdrop scrim |
| `SickCatTint` | `#6859B8` | **Blue-Violet** color filter for `SICK` cat sprites (translucent `BlendMode.SrcAtop` at `35%–45%` alpha, or `BlendMode.Modulate`) |

| Rarity Token (Dark) | Hex | Background Tint (`Bg`) | Rarity |
| :--- | :--- | :--- | :--- |
| `RarityBasic` | `#B5A59A` | `RarityBasicBg = #3E312B` | `BASIC` |
| `RarityEpic` | `#B29CE8` | `RarityEpicBg = #2E2640` | `EPIC` |
| `RarityLegendary` | `#F0C466` | `RarityLegendaryBg = #3D3018` | `LEGENDARY` |

---

## 3. Typography (`core/theme/Type.kt`)

Two font families work together via `PurrmodoroTypography`:
1. **Display / Pixel Font** (e.g., *Silkscreen* or *Press Start 2P*): Used **strictly for numerals and short fixed English UI keywords** (`25:00`, `+20`, `CATDEX`, `EPIC`, `MENU`) so retro pixel styling stays sharp and consistent.
2. **Body / UI Sans-Serif Font** (e.g., *Nunito* or *Plus Jakarta Sans* with full Vietnamese glyph coverage): Used for **100% of user-created content and Vietnamese text** (Task titles, Tags, Cat names), plus descriptions, Shop/Catdex details, and Stats labels. Never mix pixel and fallback fonts inside the same text run.

| Style Token | Font Family | Size / Line Height | Weight | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `displayTimer` | Pixel / Display | `48.sp` / `52.sp` | `Bold` | Center Pomodoro countdown (`25:00`), `tabularNums` |
| `headlineScreen` | Pixel / Display | `18.sp` / `24.sp` | `Bold` | Top App Bar screen titles (`Tasks`, `Stats`, `Focus Session`) |
| `titleCard` | Sans-Serif | `16.sp` / `22.sp` | `Bold` | Task titles, modal headers, Shop item titles, KPI values |
| `bodyRegular` | Sans-Serif | `14.sp` / `20.sp` | `Medium` / `Normal` | Descriptions, dialog copy, helper text, history rows |
| `labelBadge` | Pixel / Mono-style | `11.sp` / `15.sp` | `Bold` | Rarity badges, priority/overdue pills, chart axes, HUD counters |
| `buttonLabel` | Pixel / Display (`Silkscreen`) | `14.sp` / `18.sp` | `Bold` | Primary/Secondary/Outline/Danger button labels (`FOCUS NOW`, `CURE (1)`, `CANCEL`, `GIVE UP`) and segmented tabs |

### Truncation & Overflow Rules
- **Active Task Banner**: `maxLines = 1` with `TextOverflow.Ellipsis`.
- **Task Card Titles**: `maxLines = 2` with `TextOverflow.Ellipsis`.
- **HUD Pills (`CoinBadge`, `Streak`)**: Flexible horizontal width (no fixed narrow caps) so large values (`12,500`, `120d`) never clip or collide on `360.dp` screens.

---

## 4. Spacing, Borders & Shapes (`core/theme/Theme.kt`)

- **Spacing Scale**: `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 24.dp`.
- **Screen Horizontal Padding**: `16.dp` for scrollable screens (`Tasks`, `Stats`, `Focus Session`); `12.dp` outer margin (plus `statusBarsPadding()` + `displayCutoutPadding()`) for floating top HUD clusters on `Cafe`.
- **System Insets & Touch Targets**: Bottom Navigation Bar and sticky bottom action areas apply `navigationBarsPadding()`; interactive controls maintain at least `48.dp × 48.dp` touch targets.
- **Corner Radii (`PurrmodoroShapes`)**:
  - `small = 8.dp` (badges, chips, mini buttons, input fields)
  - `medium = 12.dp` (standard `PurrCard`, `PurrButton`, cat slot cards, floating HUD pills)
  - `large = 16.dp` (modals, bottom sheets, `FOCUS NOW` CTA)
  - `pill = 999.dp` (`CoinBadge`, Streak pill, active Task banner pill)
- **Border Strokes**:
  - Default card/input border: `1.dp` `Border`
  - Emphasized card / selected chip / floating HUD pill: `1.5.dp` `TextPrimary` (or `Primary` when active)
  - Modal container border: `2.dp` `TextPrimary`
- **Elevation**: `0.dp` everywhere (`CardDefaults.cardElevation(defaultElevation = 0.dp)`).

---

## 5. Navigation & Screen Layouts (Wireframe v2 — 3-Tab Cafe-First)

### 5.1 Bottom Navigation Bar (3-Tab Handheld Retro Dock)

Docked container (`SurfaceSubtle` fill, `2.dp` continuous rounded `InkBorder`, `3.dp` `SurfaceLedge` bottom lip, `navigationBarsPadding()`), 3 equal tabs:
1. **Left**: `Tasks` (checklist icon)
2. **Center (Default Home)**: `Cafe` (coffee cup icon)
3. **Right**: `Stats` (bar chart icon)

Whichever tab is **active** rises above the dock rail as a rounded tactile key (`Primary` fill, `OnPrimary` icon/label, `2.dp` `InkBorder`, `3.dp` `SurfaceLedge`). Inactive tabs sit flush on the dock rail using `TextPrimary`. All 3 tabs maintain `>= 48.dp` touch targets.

### 5.2 Shared Top App Bar & Active Timer Return Path

- **Hidden on `Cafe` Home** so the Cafe pixel background covers the full tab viewport.
- **Shown (`56.dp` height) on `Tasks`, `Stats`, and `Focus Session`** *(`Tasks` and `Stats` render seamless top headers on `Background` without a horizontal divider; `Focus Session` uses `Surface` with a divider)*:
  - Left: Optional `← Cafe` back button (only on `Focus Session`) + `headlineScreen` title.
  - Right: `CoinBadge` (only `Settings` / `CFG` icon button on `Focus Session` if needed, or keep Top App Bar uncluttered).
- **Active Timer Return Path** *(when a Focus or Break session is `Running` or `Paused` and the user navigates away from `Focus Session`)*:
  - **On `Cafe` Home**: The bottom floating `FOCUS NOW` CTA transforms into a live active status pill (e.g., `FOCUSING · 18:42`, `BREAK · 04:15`, or `PAUSED · 18:42` with subtle progress fill) that returns to `Focus Session` on tap.
  - **On `Tasks`**: To avoid conflicting with the bottom-center `+` Add Task button, `Tasks` does **not** show the bottom `MiniTimerBar`. Instead, it renders a bright green (`Secondary`) **`FreeFocusTimerBanner`** at the top of the task list for Free Focus / Break (or when the linked task is filtered out), or swaps the linked task card's right-side `FOCUS` button for a bright green (`Secondary`) **`InlineTaskTimerPill`** (both switching to `AccentCoin` `CLAIM` when `isExpiredPendingClaim`).
  - **On `Stats`**: A compact **Mini Timer Bar** anchored directly above the Bottom Navigation Bar displays the active mode + live countdown (`MM:SS`) and returns to `Focus Session` on tap.

---

### 5.3 Home Tab — `Cafe` (Full-Bleed + Floating HUD)

- **Canvas**: Horizontally scrollable/pannable pixel top-down room (`cafe_bg.png`, wider than the viewport with uniform crisp pixel scaling) inside a shared scrollable container with the 3 fixed `CafeSlot`s, while floating HUD controls (`Streak`, `CoinBadge`, `HP`, `MENU`, `FOCUS NOW`) stay fixed in an outer `Box` over the viewport.
- **Floating Top-Left HUD** (`statusBarsPadding()` + `displayCutoutPadding()` + `12.dp` padding, `8.dp` vertical gap, `Surface` at ~95% alpha in Light / ~92% in Dark + `1.5.dp` `TextPrimary` border):
  - **Row 1**:
    - `Streak Pill`: Flame/streak icon + `Xd` (tapping navigates to `Stats`).
    - `CoinBadge`: `coin_fish.png` + coin balance (tapping opens the Unified Cafe Drawer directly at `Shop`).
  - **Row 2**:
    - Compact `HP` status pill: `HP` label + mini aggregate bar + summary text (e.g., `1 Sick!` in `ErrorSick` or `2/2 Healthy`). Tapping opens the **Cat Health Modal** for all Cafe slots and sick cats.
- **Floating Top-Right HUD** (`statusBarsPadding()` + `displayCutoutPadding()` + `12.dp` padding):
  - **Single Unified Menu Button (`MENU`)**: One compact floating button (with an `ErrorSick` notification badge dot if any cat is `SICK`) replacing separate `CATDEX` / `SHOP` / `BAG` buttons to keep the Cafe canvas open.
  - Tapping opens the **Unified Cafe Drawer** directly on the **`Catdex`** tab by default, with segmented sub-tabs inside to switch to `Shop` and `Bag`.
- **Center Cafe Area — 3 Fixed `CafeSlot`s**:
  - Keep the fixed `CafeSlot` model (`slotNumber: Int` `1..3`, `ownedCatId: Long?`) — **do NOT** use free-placement `InteractiveSpot` or furniture placement.
  - **Image-Relative Normalized Positioning**: Each of the 3 fixed slots MUST be positioned using normalized anchor coordinates (`anchorX`, `anchorY` in `0f..1f`) **relative to the rendered `cafe_bg.png` image bounds** (NOT raw screen percentages), so cats stay aligned with rugs/floor spots across all device aspect ratios.
  - **First-Time User Experience (FTUE)**: On first launch, the starter cat is pre-placed in Slot 1 with a subtle tap-to-pet prompt so the Cafe feels alive immediately.
  - Healthy slots show `CatSprite` (`IDLE` or `SLEEP`), cat name, state badge, and a mini `CatHpBar` beneath the cat.
  - Empty slots show a dashed `Border` box with `+` (`Place cat`) → opens `Catdex`.
  - **Unified Rule on `SICK` Cats (`0 HP`)**:
    - If a cat in a Cafe slot drops to `0 HP` (`SICK`), it **REMAINS in that Cafe slot** (it does NOT vacate the slot). It renders with `SickCatTint` (blue-violet `BlendMode.SrcAtop` at `35%–45%` alpha) applied across its pose (`IDLE` / `SLEEP`) + untinted `sick_thermometer.png` anchored at the ear.
    - **Slot Lock**: A `SICK` cat sitting in a Cafe slot **cannot be removed or swapped out for another cat** until it is cured with `Cat Food`. Tapping the sick cat in the Cafe triggers its `HISS` reaction animation (also tinted with `SickCatTint`) + `sick_pet_reaction.png` without opening a cure dialog so the animation stays unobstructed (users cure via the `HP` pill / `Cat Health Modal`, `Catdex`, or `Bag`).
    - An unassigned `SICK` cat (not in a Cafe slot) cannot be placed into an empty Cafe slot until cured; it remains visible in `Cat Health Modal` and `Catdex` with a `Cure` action.
- **Middle-Bottom Floating CTA**:
  - Prominent `PurrButton` (`Primary`, `~224.dp` wide, `large` shape): **`FOCUS NOW`** (or live `FOCUSING · MM:SS` / `BREAK · MM:SS` / `PAUSED · MM:SS` pill when a timer is active), centered `16.dp` above the Bottom Nav Bar. Tapping navigates to `Focus Session` (under the Center Home tab).
- **Asset Prep & Post-MVP Extensibility Notes** *(strictly out of MVP scope)*:
  - **Toys (`Post-MVP`)**: Leave ~`1.2–1.3x` cat-width clearance around each `CafeSlot` in `cafe_bg.png`. Post-MVP toys only require adding a nullable `toyId: String?` field to `CafeSlot`, rendering the toy at a fixed relative offset beside the cat's paws inside the `CafeSlot` `Box` (independent toy bob/wiggle animation while the cat keeps `IDLE`/`SLEEP` + tap reactions).
  - **Room Expansion (`Post-MVP`)**: Future Cafe expansion will switch between **discrete Areas/Rooms** (each with its own horizontally scrollable room background image and fixed normalized `CafeSlot` coordinate set) via a room selector.

---

### 5.4 Sub-Screen of Home — `Focus Session` (Config & Running)

Stays anchored under the Center Home tab with `← Cafe` on the Top App Bar. Designed so the entire `Idle` screen fits **above the fold with zero scrolling** for 1-tap session start (`navigationBarsPadding()` applied to the sticky bottom action area).

1. **Active Task Banner**: Pill showing attached Task title (`maxLines = 1`, `Ellipsis`) + color Tag chip + `×` clear button (`48.dp` hit area) (or `"No task linked — Free Focus"`). Slides down smoothly (`slideInVertically`) when opened via a Task's `Focus` button.
2. **Mode Switcher**: 2-segment pill (`Focus` | `Break`) — one unified `Break` mode with user-configurable duration (no separate Short/Long Break tabs).
3. **Companion Cat Picker & Tap-to-Edit Timer (Central Card)**:
   - **Companion Cat Picker**: User can select **any unlocked cat from `Catdex`** (not restricted to cats currently placed in Cafe slots) so users aren't blocked by Cafe slot limits. `SICK` cats (`0 HP`) display their `SICK` badge and prompt to cure before selection *(TBD / Open Question: exact companion selection & soft-lock recovery rule when all owned cats are `SICK` at `0 HP` and the user cannot afford `Cat Food` will be finalized in `002-pomodoro-timer` and `003-cafe-catdex-economy`)*.
   - **Companion Sprite**: Renders `idle.png` (tail wagging) during `Focus`; switches to `sleep.png` + `sleep_zzz.png` during `Break`.
   - **Tap-to-Edit Countdown**: `displayTimer` (`25:00` in `Focus`, user-configured default e.g. `05:00` in `Break`) + status caption + horizontal progress bar. In **`Idle` state**, tapping the timer digits (indicated by a subtle edit icon / `"Tap time to adjust"` cue) opens a compact **Duration Picker Dialog/Sheet** containing the Slider + quick presets:
     - `Focus`: `25–300` min (`25m`, `50m`, `90m`, `120m`).
     - `Break`: `5–60` min (`5m`, `15m`, `30m`, `60m`).
4. **Compact Bait Selector (`Focus` + `Idle` only)**:
   - **3 compact horizontal chips** in a single row (`None`, `Normal (xN)`, `Premium (xN)`) plus a concise 1-line drop-rate summary beneath (e.g., `"Drop chance: ~22%"` / `"~40% + Rare boost"`), keeping vertical height minimal.
   - **Hidden in `Break` mode**, replaced by a subtle `SurfaceSubtle` note: *"Break mode — no Fish Coin, no cat gacha, and no HP penalty if skipped."*
5. **Sticky Bottom Action Area**:
   - Pinned at the bottom of the screen above the Bottom Nav Bar so `START FOCUS` / `START BREAK` is always reachable in 1 tap without scrolling:
     - `Idle`: Full-width `Primary` CTA (`START FOCUS` or `START BREAK`).
     - `Running / Paused`: Split 2-column row:
       - Left: `PAUSE` / `RESUME` outline button.
       - Right (`Focus` during **Grace Period**): Instant **`CANCEL`** outline button (no HP penalty).
       - Right (`Focus` after **Grace Period**): **`Hold-to-Give-Up`** `ErrorSick` button.
       - Right (`Break`): Instant **`SKIP BREAK`** button (no HP penalty).
6. **Grace Period, Give Up & HP Penalty Flow**:
   - **Grace Period**: During the opening grace window of a `Focus` session (duration defined in `EconomyConfig.kt`, e.g., first `15` seconds), cancelling (`CANCEL`) is free: it incurs **0 HP penalty**, **refunds `1` consumed bait** (if selected), and discards the session without recording a `GIVEN_UP` row in `FocusSession`, protecting users who tap `START FOCUS` before picking a task or bait.
   - **After Grace Period**: Giving up an active `Focus` session requires `Hold-to-Give-Up` + confirmation and **deducts a fixed amount of HP from the currently selected companion cat** (defined in `EconomyConfig.kt`, e.g., `-20 HP`).
   - If the companion cat's HP drops to `0`, it transitions to `SICK` (`SickCatTint` blue-violet with translucent `BlendMode.SrcAtop` + untinted `sick_thermometer.png`). If it occupies a Cafe slot, it **stays locked in that Cafe slot** until cured with `Cat Food` (and cannot enter a slot if unassigned).

---

### 5.5 Left Tab — `Tasks`

- **Daily Anti-Farm Reward Banner**: `SurfaceSubtle` card showing `"Today's Task Bonus: X / 3 (+20 coins after ≥25m focus)"`.
- **Filter Row**: Chips for `All`, `Active`, `Completed`.
- **Task List (`PurrCard` items)**:
  - Left: Checkbox (`Secondary` when checked).
  - Center: Task title (strikethrough when done), metadata row (custom color `Tag` chip, `Priority` badge, `Deadline` or `ErrorSick` `OVERDUE` badge), and focus eligibility line (`✓ Focused ≥25m · +20c ready` or `⏱ 0/25m to unlock +20c`).
  - Right: Compact `Focus` button (`Primary` for active tasks) → links `taskId` and opens `Focus Session`. While a timer session is linked to that task, the card is highlighted (`active = true`) and its `Focus` button is replaced by the bright green (`Secondary`) **`InlineTaskTimerPill`** (or `AccentCoin` `CLAIM` when finished). For Free Focus / Break (or when a linked task is filtered out), a bright green (`Secondary`) **`FreeFocusTimerBanner`** sits at the top of the task list.
- **FAB (`+`)**: Centered bottom `Primary` rounded button above the dock (or `56.dp` bottom-right) → opens **Add/Edit Task Modal** (Title, custom color Tag picker/creator, `Low/Med/High` Priority, optional Deadline).
- **Empty State**: Centered pixel cat icon + `"No tasks yet — add one or start Free Focus!"` + quick `Add Task` action.

---

### 5.6 Right Tab — `Stats`

- **KPI Summary Row (3 cards)**: `Streak` (`X days`, `≥1 Focus/day`), `Total Focus` (`Xh Ym`), `Completed` (`N sessions`).
- **Period Switcher**: Segmented toggle (`Week (7d)` | `Month (30d)`).
- **Focus Area Line Chart Card (Pure Compose `Canvas`)**:
  - Header: Chart title + interactive tooltip pill showing selected point (e.g. `Sun: 100m (3 sessions)`).
  - **Visual Style**: Y-axis minute labels, dashed `Border` horizontal gridlines, continuous `Primary` line (`2.5.dp` stroke, rounded joins), and translucent `Primary` (`20%`–`30%` alpha) **shaded area fill** beneath the line down to the X-axis.
  - Data point circles (`Surface` fill, `Primary` stroke; active/today highlighted with solid `Primary`) respond to tap/drag to update the tooltip.
- **Recent Sessions List**: Scrollable `PurrCard` list of completed Focus sessions showing linked Task (or `"Free Focus"`), duration, and `+XX` coins earned.
- **Empty State (Day 1 / 0 min)**: Chart renders a flat `0m` baseline along the X-axis with an encouraging prompt (`"Complete your first Focus session to see your progress!"`) and a quick `Start Focus` link.

---

### 5.7 Key Modals & Bottom Sheets

1. **Cat Health Modal** *(opened from Cafe `HP` pill)*: Lists all 3 Cafe slots + any unassigned `SICK` cats in `Catdex` with `CatHpBar`, status badge, and quick `Cure (1 Food)` action. Locked `SICK` slots clearly indicate *"Cure before swapping"*.
2. **Unified Cafe Drawer (`Catdex` / `Shop` / `Bag`)** *(opened from the single Cafe `MENU` button, defaulting to `Catdex`)*: Bottom sheet (`~85%` height) with 3 sub-tabs:
   - **Catdex**: 3-column grid of all **3 MVP cats** (`1 BASIC`, `1 EPIC`, `1 LEGENDARY`), showing sprite (or silhouette `???` if locked), `RarityBadge`, `CatHpBar`, status (`Slot X` / `SICK` / `Available`), `Cure` button if `SICK`, or `Place in Cafe` action for healthy cats (`Swap` / `Remove` actions are disabled for `SICK` cats occupying a Cafe slot until cured).
   - **Shop**: Balance header + 3 item cards (`Cat Food`, `Normal Bait`, `Premium Bait`) with icon, owned count, effect description, and `Buy · XX Coin` button.
   - **Bag (Inventory)**: Displays only owned items (`owned_quantity > 0`) with quick `Use` action on `Cat Food` for sick cats (shows an empty-bag card with an `Open Shop` shortcut when no items are owned).
3. **Duration Picker Dialog/Sheet** *(opened by tapping timer digits in `Focus` or `Break` Idle state)*: Slider + quick presets (`25m / 50m / 90m / 120m` for `Focus`, `5m / 15m / 30m / 60m` for `Break`).
4. **Give Up Confirm Dialog** *(shown only after the Grace Period has elapsed)*: Explains exact HP penalty on the selected companion cat and warns if HP will hit `0` (`SICK`).
5. **Session Complete + Gacha Modal**: Displays `+XX Fish Coin`, Gacha result covering all 3 outcomes — (1) **New Cat**: sprite, name, `RarityBadge`, `NEW!` badge; (2) **Duplicate Roll**: sprite, name, `RarityBadge`, `"Already in Catdex!"` message (no second copy inserted, no coin refund); (3) **No Cat Rolled**: encouraging message — plus `Back to Cafe` / `Close` actions.
6. **Add/Edit Task Modal**.

---

## 6. Shared Components Contract (`core/ui/components/`)

All reusable UI building blocks live in `core/ui/components/` and consume `PurrmodoroTheme`:

| Component | Purpose & Rules |
| :--- | :--- |
| `CoinBadge` | Rounded pill (`Surface` + `1.5.dp` `InkBorder` / `AccentCoin` highlight) displaying `coin_fish.png` (`FilterQuality.None`) and animated integer coin count (`animateIntAsState`) in `Silkscreen` (`labelBadge`). |
| `PurrButton` | Smooth rounded (`medium = 12.dp`) tactile **2D bottom-ledge** button (`0.dp` blur elevation, `2.dp` continuous `InkBorder`, `4.dp` solid `SurfaceLedge` lip that depresses on press, default `Silkscreen` `buttonLabel` text style) with variants: `Primary` (`Primary` fill), `Secondary` (`Secondary` fill), `Outline` (`Surface` fill), `Danger` (`ErrorSick` fill). |
| `PurrCard` | Standard container (`Surface` fill, continuous `medium` `12.dp` rounded border, `0.dp` blur elevation, optional `2.dp`–`3.dp` `SurfaceLedge` bottom lip; `1.5.dp` `Border` default, `2.dp` `InkBorder` when `emphasized`, `Primary` when `active`). |
| `CatSprite` | Renders a `SpriteKey` mapped exclusively via `core/ui/SpriteMapper.kt` from flat `res/drawable-nodpi/` resources (metadata in `domain/model/CatCatalog.kt`). MUST use `FilterQuality.None`. Supports frame-based sprite-sheet playback for base poses (`IDLE_SIT`, `IDLE_LIE`, `SLEEP`), posture-matched healthy tap reactions (`WASH_SIT`, `SCRATCH`, `MEOW_SIT`, `YAWN` for sitting; `WASH_LIE`, `MEOW_LIE` for lying/resting — chosen randomly on tap; `SLEEP` ignores taps), and sick tap reaction (`HISS`); optional `SickCatTint` (translucent `BlendMode.SrcAtop` at `35%–45%` alpha or `BlendMode.Modulate`, never `SrcIn`) applied programmatically across any pose/reaction; and untinted aligned status overlays (`sick_thermometer.png`, `sleep_zzz.png`, `pet_hearts.png`, `sick_pet_reaction.png`). |
| `CatHpBar` | **10-segment** discrete pixel HP bar inside a smooth rounded (`6.dp`) frame (`Surface` track, `1.5.dp` `InkBorder`), filling segments with `Secondary` when healthy (`>50%`), `AccentCoin` when mid/low (`26%–50%`), and `ErrorSick` when critical/sick (`<=25%` or `0%`). |
| `RarityBadge` | Smooth rounded (`small = 8.dp`) badge (`labelBadge` `Silkscreen` typography, `1.5.dp` continuous border) styled with `RarityBasic` / `RarityEpic` / `RarityLegendary` foreground and `*Bg` container colors. |
| `RetroHudPill` / `RetroMenuButton` | Split two-tone rounded HUD pills (`2.dp` `InkBorder` + `3.dp` `SurfaceLedge`: colored left icon block + `Surface` right `Silkscreen` value block) for Streak/Coin/HP, and Honey Gold `MENU` button with optional `ErrorSick` alert dot. |
| `PurrSegmentedTabs` | Smooth rounded segmented tab bar (`2.dp` `InkBorder` + `3.dp` `SurfaceLedge`) with `Primary` active segment and `Surface` inactive segments (`Silkscreen` labels) shared across Cafe Drawer (`Catdex`/`Shop`/`Bag`), Focus/Break switcher, and Stats (`7d`/`30d`). |
| `RetroIcons` | Minimal Compose `Canvas` placeholder icons (Flame, Heart, Book, Checklist, Coffee Cup, Bar Chart) used until dedicated pixel PNGs are supplied. |

---

## 7. Pixel Art Rendering & Animation / Micro-Interaction Rules

1. **Crisp Pixel Art (`FilterQuality.None`) & Uniform Pixel Scale**: Every `Image` or `Canvas.drawImage` rendering pixel sprites, items, or the Cafe background MUST pass `filterQuality = FilterQuality.None` and maintain a consistent pixel scale across Cafe background, cat sprites, and overlays to avoid uneven pixel sizes ("mixels").
2. **Sprite Storage Compliance**: Per `constitution.md`, runtime sprites live flat in `res/drawable-nodpi/` with metadata (`frameCount`, `fps`, `anchorOffset`, `rarity`) defined in `domain/model/CatCatalog.kt` (no runtime `cats.json` or `AssetManager`).
3. **Companion Cat (`Focus Session`)**:
   - `Focus` mode plays `idle.png` (tail wagging) directly—do **not** add synthetic scale/breathing bounce.
   - `Break` mode plays `sleep.png` + `sleep_zzz.png`.
4. **Cafe Cat States & Tap Interactions**:
   - Healthy (`IDLE_SIT` / `IDLE_LIE`): Tapping randomly triggers a posture-matched healthy reaction (`WASH_SIT`, `SCRATCH`, `MEOW_SIT`, or `YAWN` when sitting; `WASH_LIE` or `MEOW_LIE` when lying/resting) + floating `pet_hearts.png` fade-up + light haptic feedback. Healthy cats in `SLEEP` ignore taps (no reaction or haptic).
   - Sick (`SICK`, `0 HP`): **Remains locked in its Cafe slot** (cannot be swapped or removed until cured) with `SickCatTint` (blue-violet `BlendMode.SrcAtop` at `35%–45%` alpha) applied across its pose + untinted `sick_thermometer.png` anchored at the ear. Tapping triggers the `HISS` reaction animation (also tinted with `SickCatTint`) + `sick_pet_reaction.png` without opening a cure dialog so the animation stays unobstructed (users cure via `HP` / `Cat Health Modal`, `Catdex`, or `Bag`).
5. **MVP Core Micro-Interactions (Sprint 2–3)**:
   - `CoinBadge` smooth roll-up (`animateIntAsState`) + haptic feedback on primary actions & duration slider steps.
   - `Active Task Banner` slides down (`AnimatedVisibility`) when launched from `Tasks`.
   - `Area Line Chart` point tap/drag updates the tooltip cleanly.
6. **Week 4 Polish (`P1-should` — defer if behind schedule)**:
   - **Gacha Reveal**: Silhouette wiggle (`~1–1.5s`) followed by spring scale-pop reveal of the unlocked cat.
   - **Grace Period → Hold-to-Give-Up**: Free instant `CANCEL` during the opening Grace Period, transitioning to `~1.2–1.5s` press-and-hold progress fill on `Give Up` once the Grace Period expires to prevent accidental HP loss.

---

## 8. Constitution Compliance Checklist

- [ ] No hardcoded `Color(0x...)` or custom `TextStyle` inside `feature/` packages (both Light and Dark themes resolve through `PurrmodoroTheme`).
- [ ] All pixel sprites use `FilterQuality.None`, map exclusively via `SpriteKey` in `core/ui/SpriteMapper.kt`, and apply translucent `BlendMode.SrcAtop` (or `BlendMode.Modulate`) for `SickCatTint`.
- [ ] Edge-to-edge screens properly consume `WindowInsets` (`statusBarsPadding()` + `displayCutoutPadding()` on `Cafe` top HUD; `navigationBarsPadding()` on Bottom Nav / sticky action bars) and enforce `48.dp` minimum touch targets.
- [ ] Stats Area Line Chart is implemented with pure Compose `Canvas` (no Android View chart libraries).
- [ ] `core/ui/` and `feature/` remain free of business/economy magic numbers (`EconomyConfig.kt` owns HP deduction, Grace Period duration, coin rates, and gacha odds).
