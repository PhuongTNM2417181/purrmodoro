# Purrmodoro UI Guidelines & Design Tokens (`001-core-architecture`)

> **Status**: Drafted on `spec/001-core-architecture` (Issue `#2`)  
> **Scope**: Shared visual tokens, typography, spacing, navigation shell, screen layouts (Wireframe v2), shared components, and pixel-art/animation rules for all MVP features (`002`–`005`).  
> **Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)

---

## 1. Visual Direction & Language

- **Theme Concept**: **Cozy Cat Cafe × Retro Pixel Art** — warm cream paper backdrop, clean white cards, tactile espresso-brown typography, and crisp pixel-art sprites.
- **UI Copy Language**: **English** for all UI labels, buttons, badges, and dialogs, paired with fonts that fully support **Vietnamese diacritics** (e.g., for user-created Task titles, Tags, and Cat names if localized).
- **Surface & Elevation Language**:
  - **Flat Material 3**: `0.dp` shadow elevation across all cards, buttons, and HUD pills (no drop shadows).
  - **Crisp Borders**: Use `1.dp` (`Border`) for default cards/inputs and `1.5.dp`–`2.dp` (`TextPrimary` or `Primary`) for active states, floating HUD elements on the Cafe background, and primary dialogs.
- **Edge-to-Edge**: The Home (`Cafe`) tab renders its pixel top-down cafe background **full-bleed** across the entire tab viewport behind floating HUD controls.

---

## 2. Design Tokens — Color Palette (`core/theme/Color.kt`)

All colors MUST be defined in `core/theme/Color.kt` and exposed via `PurrmodoroTheme`. **Hardcoding `Color(0x...)` inside `feature/` is prohibited.**

### 2.1 Core Palette

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `Background` | `#FAF7F2` | Default screen background (`Tasks`, `Stats`, `Focus Session`) |
| `Surface` | `#FFFFFF` | Card backgrounds, modal sheets, Top App Bar, Bottom Nav, floating HUD base (`95%` alpha over Cafe) |
| `SurfaceSubtle` | `#F2EAE0` | Subtle containers, inactive pill tracks, filter chips, daily cap banner, HP bar track |
| `Border` | `#E8DDD0` | Default `1.dp` dividers, card borders, input outlines |
| `Primary` | `#D96B43` | Primary CTAs (`FOCUS NOW`, `START FOCUS`), active Bottom Nav indicator, active chart stroke & gradient base |
| `Secondary` | `#5E9A7E` | Positive/completed indicators (`✓ Eligible +20 coin`, `Cat Food` cure/heal feedback, healthy HP bar fill) |
| `AccentCoin` | `#E6A119` | `Fish Coin` badge accent, coin reward highlights, Streak badge accent |
| `ErrorSick` | `#D64F4F` | `SICK` badges, `OVERDUE` badges, `Give Up` warning/hold progress, low HP warning (`<= 25%`) |
| `TextPrimary` | `#2D231E` | Primary headings, timer digits, body text, strong HUD/dialog outlines |

### 2.2 Supporting Semantic Tokens

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `TextSecondary` | `#7A6A5F` | Captions, timestamps, inactive tab labels, helper notes (`0/25m`) |
| `OnPrimary` | `#FFFFFF` | Text/icons on `Primary` buttons |
| `OnAccent` | `#2D231E` | Text/icons on `AccentCoin` highlights |
| `Scrim` | `#2D231E` (`50%` alpha) | Modal/bottom-sheet backdrop scrim |
| `SickCatTint` | `#1E3A5F` | **Dark Blue** color filter/tint applied to `SICK` cat sprites |

### 2.3 Cat Tier Tokens

Harmonized with the warm cafe palette for `Catdex` cards, `TierBadge`, and `Gacha` result modals:

| Token Name | Hex | Background Tint (`Bg`) | Tier |
| :--- | :--- | :--- | :--- |
| `TierBasic` | `#8C7B70` | `TierBasicBg = #F2EAE0` | `BASIC` (3 cats) |
| `TierEpic` | `#7B61B8` | `TierEpicBg = #F0EAF8` | `EPIC` (3 cats) |
| `TierLegendary` | `#D99116` | `TierLegendaryBg = #FCF3DF` | `LEGENDARY` (1 cat) |

---

## 3. Typography (`core/theme/Type.kt`)

Two font families work together via `PurrmodoroTypography`:
1. **Display / Pixel Font** (e.g., *Silkscreen* or *Press Start 2P* for numerals/ASCII headers, with fallback to bold rounded sans for Vietnamese characters if needed): Used for timer countdown, screen titles, numeric badges, and primary pixel CTAs.
2. **Body / UI Sans-Serif Font** (e.g., *Nunito* or *Plus Jakarta Sans* with full Vietnamese glyph coverage): Used for Task titles, descriptions, Shop/Catdex details, and Stats labels.

| Style Token | Font Family | Size / Line Height | Weight | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `displayTimer` | Pixel / Display | `48.sp` / `52.sp` | `Bold` | Center Pomodoro countdown (`25:00`), `tabularNums` |
| `headlineScreen` | Pixel / Display | `18.sp` / `24.sp` | `Bold` | Top App Bar screen titles (`Tasks`, `Stats`, `Focus Session`) |
| `titleCard` | Sans-Serif | `14.sp` / `20.sp` | `Bold` | Task titles, modal headers, Shop item titles, KPI values |
| `bodyRegular` | Sans-Serif | `12.sp` / `18.sp` | `Medium` / `Normal` | Descriptions, dialog copy, helper text, history rows |
| `labelBadge` | Pixel / Mono-style | `10.sp` / `14.sp` | `Bold` | Tier badges, priority/overdue pills, chart axes, HUD counters |

---

## 4. Spacing, Borders & Shapes (`core/theme/Theme.kt`)

- **Spacing Scale**: `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 24.dp`.
- **Screen Horizontal Padding**: `16.dp` for scrollable screens (`Tasks`, `Stats`, `Focus Session`); `12.dp` outer margin for floating HUD clusters on `Cafe`.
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

### 5.1 Bottom Navigation Bar (3 Tabs)

Fixed `64.dp` height (`Surface` background, `1.dp` top `Border`), 3 equal tabs:
1. **Left**: `Tasks`
2. **Center (Default Home)**: `Cafe`
3. **Right**: `Stats`

Active tab uses `Primary` icon/text + `2.dp` top indicator bar in `Primary` (or subtle `SurfaceSubtle` fill). Inactive tabs use `TextSecondary`.

### 5.2 Shared Top App Bar

- **Hidden on `Cafe` Home** so the Cafe pixel background covers the full tab viewport.
- **Shown (`56.dp` height) on `Tasks`, `Stats`, and `Focus Session`**:
  - Left: Optional `← Cafe` back button (only on `Focus Session`) + `headlineScreen` title.
  - Right: `CoinBadge` + optional `Settings` (`CFG`) icon button (only on `Focus Session`).

---

### 5.3 Home Tab — `Cafe` (Full-Bleed + Floating HUD)

- **Canvas**: Full-bleed static pixel top-down background (`cafe_bg.png`, `ContentScale.Crop` / crisp pixel scaling) covering the entire tab area.
- **Floating Top-Left HUD** (`12.dp` padding, `8.dp` vertical gap, `Surface` at ~95% alpha + `1.5.dp` `TextPrimary` border):
  - **Row 1**:
    - `Streak Pill`: Flame/streak icon + `Xd` (tapping navigates to `Stats`).
    - `CoinBadge`: `coin_fish.png` + coin balance (tapping opens `Shop`).
  - **Row 2**:
    - Compact `HP` status pill: `HP` label + mini aggregate bar + summary text (e.g., `1 Sick!` in `ErrorSick` or `2/2 Healthy`). Tapping opens the **Cat Health Modal** for all 3 slots.
- **Floating Top-Right HUD** (vertical stack hugging the right edge to keep the center cafe open):
  - `CATDEX` (`x / 7`) button → opens Unified Drawer at `Catdex` tab.
  - `SHOP` button → opens Unified Drawer at `Shop` tab.
  - `BAG` (Inventory item count) button → opens Unified Drawer at `Bag` tab.
- **Center Cafe Area — 3 Fixed Cat Slots**:
  - 3 fixed slot anchors arranged cleanly in the room (e.g., 2 top slots + 1 bottom-center slot).
  - Healthy slots show `CatSprite` (`IDLE` or `SLEEP`), cat name, state badge, and a mini `CatHpBar` beneath the cat.
  - Empty slots show a dashed `Border` box with `+` (`Place cat`) → opens `Catdex`.
  - **Rule on `SICK` cats**: When a cat reaches `0 HP` (`SICK`), it **refuses to sit in the Cafe** (automatically vacates its Cafe slot and cannot be placed back into a Cafe slot until cured with `Cat Food` inside `Catdex` / `Cat Health`). Empty or vacated slots display the dashed `+` prompt (or optional subtle sick indicator inside `Catdex` / `HP` HUD).
- **Middle-Bottom Floating CTA**:
  - Prominent `PurrButton` (`Primary`, `~224.dp` wide, `large` shape): **`FOCUS NOW`**, centered `16.dp` above the Bottom Nav Bar. Tapping navigates to `Focus Session` (under the Center Home tab).

---

### 5.4 Sub-Screen of Home — `Focus Session` (Config & Running)

Stays anchored under the Center Home tab with `← Cafe` on the Top App Bar.

1. **Active Task Banner**: Pill showing attached Task title + color Tag chip + `×` clear button (or `"No task linked — Free Focus"`). Slides down smoothly (`slideInVertically`) when opened via a Task's `Focus` button.
2. **Mode Switcher**: 3-segment pill (`Focus` | `Short Break` | `Long Break`).
3. **Companion Cat Picker & Stage (Central Card)**:
   - **Companion Cat Picker**: User can select **any unlocked cat from `Catdex`** (not restricted to cats currently placed in Cafe slots) so users aren't blocked or frustrated by Cafe slot limits. `SICK` cats (`0 HP`) show their `SICK` badge and prompt to cure before selection (or warn clearly).
   - **Companion Sprite**: Renders `idle.png` (tail wagging) during `Focus`; switches to `sleep.png` + `sleep_zzz.png` during `Short/Long Break`.
   - **Countdown**: `displayTimer` (`25:00`) + status caption + horizontal progress bar.
   - **Duration Controls (Idle only)**:
     - `Focus`: Slider + quick presets (`25m`, `50m`, `90m`, `120m`) from **`25–300` min**.
     - `Short / Long Break`: Slider + quick presets (`5m`, `15m`, `30m`, `60m`) from **`5–60` min** (defaults `5m` / `15m`).
4. **Bait Selector (Focus + Idle only)**:
   - 3 selectable cards: `None (~22%)`, `Normal Bait (~40%)`, `Premium Bait (~40% + Rare)` showing owned inventory count.
   - **Hidden in Break modes**, replaced by a subtle `SurfaceSubtle` note: *"Break mode — no Fish Coin, no cat gacha, and no HP penalty if skipped."*
5. **Action Buttons**:
   - `Idle`: Full-width `Primary` CTA (`START FOCUS` or `START BREAK`).
   - `Running / Paused`: Split 2-column row (`PAUSE`/`RESUME` outline button + **`Hold-to-Give-Up`** `ErrorSick` button for Focus, or instant **`SKIP BREAK`** button for Break).
6. **Give Up & HP Penalty Flow**:
   - Giving up an active `Focus` session **deducts a fixed amount of HP from the currently selected companion cat** (defined in `EconomyConfig.kt`, e.g., `-20 HP`).
   - If the companion cat's HP drops to `0`, it transitions to `SICK` (`SickCatTint` dark blue + thermometer), leaves any Cafe slot it occupied, and cannot re-enter the Cafe until cured with `Cat Food`.

---

### 5.5 Left Tab — `Tasks`

- **Daily Anti-Farm Reward Banner**: `SurfaceSubtle` card showing `"Today's Task Bonus: X / 3 (+20 coins after ≥25m focus)"`.
- **Filter Row**: Chips for `All`, `Active`, `Completed`.
- **Task List (`PurrCard` items)**:
  - Left: Checkbox (`Secondary` when checked).
  - Center: Task title (strikethrough when done), metadata row (custom color `Tag` chip, `Priority` badge, `Deadline` or `ErrorSick` `OVERDUE` badge), and focus eligibility line (`✓ Focused ≥25m · +20c ready` or `⏱ 0/25m to unlock +20c`).
  - Right: Compact `Focus` button (`Primary` for active tasks) → links `taskId` and opens `Focus Session`.
- **FAB (`+`)**: `56.dp` `Primary` rounded button at bottom-right → opens **Add/Edit Task Modal** (Title, custom color Tag picker/creator, `Low/Med/High` Priority, optional Deadline).

---

### 5.6 Right Tab — `Stats`

- **KPI Summary Row (3 cards)**: `Streak` (`X days`, `≥1 Focus/day`), `Total Focus` (`Xh Ym`), `Completed` (`N sessions`).
- **Period Switcher**: Segmented toggle (`Week (7d)` | `Month (30d)`).
- **Focus Area Line Chart Card (Pure Compose `Canvas`)**:
  - Header: Chart title + interactive tooltip pill showing selected point (e.g. `Sun: 100m (3 sessions)`).
  - **Visual Style**: Y-axis minute labels, dashed `Border` horizontal gridlines, continuous `Primary` line (`2.5.dp` stroke, rounded joins), and translucent `Primary` (`20%`–`30%` alpha) **shaded area fill** beneath the line down to the X-axis.
  - Data point circles (`Surface` fill, `Primary` stroke; active/today highlighted with solid `Primary`) respond to tap/drag to update the tooltip.
- **Recent Sessions List**: Scrollable `PurrCard` list of completed Focus sessions showing linked Task (or `"Free Focus"`), duration, and `+XX` coins earned.

---

### 5.7 Key Modals & Bottom Sheets

1. **Cat Health Modal** *(opened from Cafe `HP` pill)*: Lists all 3 Cafe slots + any `SICK` cats in Catdex with `CatHpBar`, status badge, and quick `Cure (1 Food)` action.
2. **Unified Cafe Drawer (`Catdex` / `Shop` / `Bag`)**: Bottom sheet (`~85%` height) with 3 sub-tabs:
   - **Catdex**: 3-column grid of all **7 cats** (`3 BASIC`, `3 EPIC`, `1 LEGENDARY`), showing sprite (or silhouette `???` if locked), `TierBadge`, `CatHpBar`, status (`Slot X` / `SICK` / `Available`), `Cure` button if `SICK`, or `Place in Cafe` action for healthy cats.
   - **Shop**: Balance header + 3 item cards (`Cat Food`, `Normal Bait`, `Premium Bait`) with icon, owned count, effect description, and `Buy · XX Coin` button.
   - **Bag (Inventory)**: Owned quantities of `Cat Food`, `Normal Bait`, `Premium Bait` with quick `Use` action on `Cat Food` for sick cats.
3. **Give Up Confirm Dialog**: Explains exact HP penalty on the selected companion cat and warns if HP will hit `0` (`SICK`).
4. **Session Complete + Gacha Modal**: Displays `+XX Fish Coin`, Gacha result (cat sprite, name, `TierBadge`, or encouraging message if no cat rolled), and `Back to Cafe` / `Close` actions.
5. **Add/Edit Task Modal** & **Timer Break Settings Dialog** (`5–60m` defaults).

---

## 6. Shared Components Contract (`core/ui/components/`)

All reusable UI building blocks live in `core/ui/components/` and consume `PurrmodoroTheme`:

| Component | Purpose & Rules |
| :--- | :--- |
| `CoinBadge` | Pill (`SurfaceSubtle` + `AccentCoin` border/icon) displaying `coin_fish.png` (`FilterQuality.None`) and animated integer coin count (`animateIntAsState`). |
| `PurrButton` | Flat (`0.dp` elevation) rounded button with `1.5.dp` border and variants: `Primary` (`Primary` fill), `Secondary` (`Secondary` fill), `Outline` (`Surface` fill + `TextPrimary` border), `Danger` (`ErrorSick` fill/border). |
| `PurrCard` | Standard container (`Surface` fill, `1.dp` `Border` stroke, `medium` `12.dp` radius, `0.dp` elevation). |
| `CatSprite` | Renders a `SpriteKey` mapped exclusively via `core/ui/SpriteMapper.kt` from flat `res/drawable-nodpi/` resources (metadata in `domain/model/CatCatalog.kt`). MUST use `FilterQuality.None`. Supports frame-based sprite-sheet playback (`IDLE`, `SLEEP`, `PET`), optional `SickCatTint` (`#1E3A5F` dark blue `ColorFilter`), and aligned status overlays (`sick_thermometer.png`, `sleep_zzz.png`, `pet_hearts.png`, `sick_pet_reaction.png`). |
| `CatHpBar` | Compact horizontal bar (`SurfaceSubtle` track, `1.dp` `Border`, rounded `small`) using `Secondary` fill when healthy (`>25%`), `AccentCoin` when mid/low, and `ErrorSick` when critical/sick (`<=25%` or `0%`). |
| `TierBadge` | Compact pill (`labelBadge` typography) styled with `TierBasic` / `TierEpic` / `TierLegendary` foreground and `*Bg` container colors. |

---

## 7. Pixel Art Rendering & Animation / Micro-Interaction Rules

1. **Crisp Pixel Art (`FilterQuality.None`)**: Every `Image` or `Canvas.drawImage` rendering pixel sprites, items, or the Cafe background MUST pass `filterQuality = FilterQuality.None`.
2. **Sprite Storage Compliance**: Per `constitution.md`, runtime sprites live flat in `res/drawable-nodpi/` with metadata (`frameCount`, `fps`, `anchorOffset`, `tier`) defined in `domain/model/CatCatalog.kt` (no runtime `cats.json` or `AssetManager`).
3. **Companion Cat (`Focus Session`)**:
   - `Focus` mode plays `idle.png` (tail wagging) directly—do **not** add synthetic scale/breathing bounce.
   - `Break` mode plays `sleep.png` + `sleep_zzz.png`.
4. **Cafe Cat States & Tap Interactions**:
   - Healthy (`IDLE` / `SLEEP`): Tapping triggers `pet.png` animation + floating `pet_hearts.png` fade-up + light haptic feedback.
   - Sick (`SICK`, `0 HP`): Uses static lying pose from `sleep.png` + `SickCatTint` (`#1E3A5F` dark blue) + `sick_thermometer.png` anchored at the ear. Tapping displays `sick_pet_reaction.png` and prompts to cure with `Cat Food`.
5. **MVP Core Micro-Interactions (Sprint 2–3)**:
   - `CoinBadge` smooth roll-up (`animateIntAsState`) + haptic feedback on primary actions & duration slider steps.
   - `Active Task Banner` slides down (`AnimatedVisibility`) when launched from `Tasks`.
   - `Area Line Chart` point tap/drag updates the tooltip cleanly.
6. **Week 4 Polish (`P1-should` — defer if behind schedule)**:
   - **Gacha Reveal**: Silhouette wiggle (`~1–1.5s`) followed by spring scale-pop reveal of the unlocked cat.
   - **Hold-to-Give-Up**: `~1.2–1.5s` press-and-hold progress fill on the Give Up button to prevent accidental HP loss.

---

## 8. Constitution Compliance Checklist

- [ ] No hardcoded `Color(0x...)` or custom `TextStyle` inside `feature/` packages.
- [ ] All pixel sprites use `FilterQuality.None` and map exclusively via `SpriteKey` in `core/ui/SpriteMapper.kt`.
- [ ] Stats Area Line Chart is implemented with pure Compose `Canvas` (no Android View chart libraries).
- [ ] `core/ui/` and `feature/` remain free of business/economy magic numbers (`EconomyConfig.kt` owns HP deduction, coin rates, and gacha odds).
