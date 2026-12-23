# Feature Specification: Cat Cafe, Catdex & Gacha Economy (`003-cafe-catdex-economy`)

**Feature Branch**: `spec/003-cafe-catdex-economy` *(drafted on `spec/003-004-cafe-tasks`)*  
**Created**: 2026-12-16  
**Status**: Draft  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**Core Architecture**: [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](../001-core-architecture/ui-guidelines.md)  
**Issue Reference**: `#4` (`spec(cafe): write 003-cafe-catdex-economy spec, plan & tasks`)

**Input**: User description: "Finalize the Gacha probability table (None/Normal/Premium Bait), the Fish Coin earn formula by Focus duration, the SICK cat (0 HP) slot-lock rules, and the soft-lock recovery mechanism when all owned cats are SICK and Wallet balance is below 30 coins to buy Cat Food."

---

## Clarifications

### Session 2026-12-16

- Q: How should the scope boundary between `003-cafe-catdex-economy` and `002-pomodoro-timer` be defined for Focus rewards, Gacha, and Solo Recovery? -> A: Option A — `003` specifies and owns the domain/repository contracts (coin calculation, Gacha rolling, Bait reservation/refund, HP penalty/curing, `SICK` slot-lock, and Solo Recovery eligibility state), all Cafe UI (`Cafe`, `Unified Cafe Drawer`, `Cat Health Modal`), and Debug Economy controls; `002-pomodoro-timer` owns all Focus UI (`Focus Session` screen, coin reward display, and the `Session Complete + Gacha Modal` including reveal presentation).
- Q: When does a `HEALTHY` cat placed in a `CafeSlot` on the Cafe Home screen transition to `SLEEP` (sleeping with `Zzz` overlay) instead of `IDLE`? -> A: Randomly assign `50%` `IDLE` / `50%` `SLEEP` for each occupied `HEALTHY` `CafeSlot` (when entering Cafe Home or placing/curing a cat into a slot); tapping a `HEALTHY` awake cat triggers a posture-matched random petting reaction (sitting vs lying/resting), tapping a `HEALTHY` sleeping cat (`SLEEP`) triggers no reaction or haptic, and `SICK` cats remain in `SICK` state.
- Q: Should Gacha reveal UI live in `003` or strictly in `002-pomodoro-timer`, how should the upgraded Gacha + 4-day Streak bonus work, and should Cafe launch include a `"Tap to pet!"` prompt? -> A: All Focus/Gacha/coin-reward UI lives strictly in `002-pomodoro-timer` (`003` is engine/repository-only for Focus settlement); use Option A Gacha rates (`20% / 45% / 70%` base drop + `+5%` per step across a 4-day Streak cycle: `Day 1: +0%`, `Day 2: +5%`, `Day 3: +10%`, `Day 4: +15%`, resetting to `+0%` on `Day 5`); and expand Cafe horizontal panning, 2-way slot placement, and organic petting with NO `"Tap to pet!"` prompt so users discover petting naturally.
- Q: How should Bait pricing and Starter Wallet Balance be rebalanced to prevent hourly `Premium Bait` roll spam while preserving `1` Fish Coin/minute and `Cat Food = 30` coins? -> A: Keep `Cat Food = 30` coins and `1` Fish Coin/minute earn rate, raise `Normal Bait` to `75` coins and `Premium Bait` to `150` coins (matching the upgraded `20% / 45% / 70%` + Streak Gacha odds), and set Starter Wallet Balance to `150` Fish Coins (satisfying `001-core-architecture`'s `starter >= PREMIUM_BAIT.price` rule; requires syncing the seed values in `PurrmodoroDatabase.kt` during `#8`).

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Focus Reward, Bait & Streak-Boosted Gacha Settlement Contract (Priority: P1)

When a Focus or Break session outcome is settled, the economy engine calculates Fish Coins strictly from completed Focus duration (`1` Fish Coin per Focus minute), enforces Bait reservation/refund rules, and executes a Gacha cat discovery roll (for `COMPLETED` `FOCUS` sessions with a `HEALTHY` companion) using the locked `None`, `Normal Bait`, and `Premium Bait` base drop rates plus the 4-day repeating Streak drop bonus (`+0%` on Day 1, `+5%` on Day 2, `+10%` on Day 3, `+15%` on Day 4, resetting to `+0%` on Day 5). Settlement returns a structured result (`coinsEarned`, `gachaOutcome`: `NEW`, `DUPLICATE`, or `NONE`, `rolledCatId`) and updates `Wallet`, `InventoryItem`, and `OwnedCat` atomically for `002-pomodoro-timer` to render in its own reward/Gacha UI.

**Why this priority**: The Focus-to-Coins-to-Gacha settlement contract is the shared economic core consumed by `002-pomodoro-timer` at session completion. Defining these rules cleanly at the domain and repository boundary allows Dev B to test and ship all economy formulas independently while `002-pomodoro-timer` owns all Focus reward and Gacha presentation UI.

**Independent Test**: Invoke the economy reward, bait reservation/refund, and Gacha settlement contract directly across durations (`25m`, `30m`, `50m`, `120m`, `300m`), session outcomes (`COMPLETED`, Grace `CANCEL`, post-grace `GIVEN_UP`, `BREAK`), streak counts (`0`, `1`, `2`, `3`, `4`, `5`, `8`), and all 3 bait tiers (`None`, `Normal Bait`, `Premium Bait`), verifying exact coin payouts, inventory mutations, and `NEW` / `DUPLICATE` / `NONE` outcomes without any UI dependencies.

**Acceptance Scenarios**:

1. **Given** a `25`-minute `FOCUS` session completes (`COMPLETED`) with a `HEALTHY` companion cat, `NONE` bait, and `streakDays = 1` (or `5`, resetting the 4-day cycle), **When** economy settlement runs, **Then** it calculates `25` Fish Coins (`1` coin/minute), increases `Wallet` balance by `25`, and executes 1 Gacha roll under `NONE` base odds (`20%` total cat drop: `14.0%` `Mochi`, `4.0%` `Matcha`, `2.0%` `Yuzu`; `80.0%` `NONE`).
2. **Given** the user owns `1` `Normal Bait` (`75` coins) or `1` `Premium Bait` (`150` coins) and has `streakDays = 4` (peak `+15%` Streak bonus), **When** `1` bait unit is reserved at `FOCUS` start, **Then** `Bag` inventory decrements by `1` immediately (and refunds `+1` only if cancelled within the `<= 15s` Grace Period); and **When** a `50`-minute `FOCUS` session completes (`COMPLETED`) with a `HEALTHY` companion, **Then** settlement credits `50` Fish Coins and resolves 1 Gacha roll using that bait tier's boosted drop chance (`60%` for `NORMAL_BAIT`, `85%` for `PREMIUM_BAIT`).
3. **Given** a `COMPLETED` Focus Gacha roll selects a species not yet in `OwnedCat` (`Matcha` or `Yuzu`), **When** settlement executes, **Then** that species is unlocked in `OwnedCat` at `HEALTHY` (`100 HP`) as `Available` (unassigned to any `CafeSlot`), existing `CafeSlot`s remain unchanged, and the settlement result returns Gacha outcome `NEW` with the rolled `cat_id`.
4. **Given** a `COMPLETED` Focus Gacha roll selects a species already in `OwnedCat` (`Mochi`), **When** settlement executes, **Then** no duplicate ownership record is created, `0` Fish Coins are refunded, the rolled `cat_id` is preserved for session history, and the settlement result returns Gacha outcome `DUPLICATE`.
5. **Given** a `BREAK` session (`5–60` minutes) ends as `COMPLETED` or `SKIPPED`, **When** settlement runs, **Then** `0` Fish Coins are credited, `0` bait is consumed, no Gacha roll runs (outcome `NONE`, `cat_id = NULL`), and `0` HP is deducted.

---

### User Story 2 - Interactive Cat Cafe Home, Background Panning, Slot Placement & Organic Petting (Priority: P1)

On opening the app, the user lands on a full-bleed horizontally pannable Cat Cafe room displaying 3 fixed slots, fixed floating HUD pills (`Streak`, `Fish Coin` balance, `HP` summary, and `MENU`), and a prominent `FOCUS NOW` button. On first launch, starter cat `Mochi` (`BASIC`) is relaxing in Slot 1 with `150` Fish Coins in the Wallet and no tutorial overlay (`"Tap to pet!"` is omitted so users discover petting naturally). Users can pan smoothly left and right across the cafe room while cats stay anchored to the floor, tap cats for organic petting reactions, tap empty slots or open `Catdex` to place, swap, or remove healthy cats across the 3 slots, and navigate via the HUD controls.

**Why this priority**: The Cat Cafe is the default Home screen and primary tactile reward space; smooth room panning, intuitive two-way slot management, and natural cat interactions make the cafe feel alive without obstructing the art with tutorial prompts.

**Independent Test**: Launch on a fresh state to verify Slot 1 has `Mochi` (`100 HP`, `IDLE`) with no `"Tap to pet!"` prompt, Slots 2–3 are `EMPTY`, Wallet shows `150` Fish Coins; drag left/right across the cafe background to verify clamped horizontal panning with fixed HUD/Bottom Nav and synchronized slot positions; tap healthy vs sick cats to verify reactions; test two-way slot placement/swap/removal from both empty `+ Place cat` slots and `Catdex`; and verify all HUD shortcuts.

**Acceptance Scenarios**:

1. **Given** a freshly initialized offline state, **When** the user views the Cafe Home screen, **Then** the cafe background centers on the room with Slot 1 displaying `Mochi` (`BASIC`, `100 HP`, `IDLE`) and **no** `"Tap to pet!"` prompt, Slots 2 and 3 displaying empty `+ Place cat` placeholders, and the Wallet pill showing `150` Fish Coins.
2. **Given** the cafe room backdrop is wider than the screen viewport, **When** the user drags horizontally left or right across the Cafe canvas, **Then** the room background pans smoothly clamped to the left and right edges (never exposing blank gaps), all 3 `CafeSlot`s move in lockstep with their normalized room floor anchors, floating HUD pills and the Bottom Navigation Bar remain stationary, and a horizontal drag does not accidentally trigger a cat tap or empty-slot click.
3. **Given** the user taps an occupied `HEALTHY` awake cat in a Cafe slot (`IDLE_SIT` or `IDLE_LIE`), **When** the tap registers, **Then** the cat plays a randomly chosen posture-matched transient reaction (`WASH_SIT`, `SCRATCH`, `MEOW_SIT`, or `YAWN` for sitting; `WASH_LIE` or `MEOW_LIE` for lying/resting) with floating hearts and subtle haptic feedback before returning to its base pose (and handles rapid repeated taps cleanly without corrupting persisted slot state); tapping a `HEALTHY` sleeping cat (`SLEEP`) triggers no reaction or haptic.
4. **Given** the user taps an `EMPTY` `CafeSlot` (`+ Place cat`) on Cafe Home, **When** the tap registers, **Then** the Unified Cafe Drawer opens to the `Catdex` sub-tab pre-targeted to that slot so selecting an `Available` `HEALTHY` cat places it directly into that slot.
5. **Given** the user opens `Catdex` via the top-right `MENU` button, **When** browsing the 3-column grid (`Mochi`, `Matcha`, `Yuzu`), **Then** unlocked cats display their rarity badge, HP bar, and status (`Slot X` / `SICK` / `Available`), locked species appear as `???` silhouettes, and the user can `Place in Cafe`, `Swap` a `HEALTHY` cat into another slot, or `Remove` a `HEALTHY` cat back to `Available` (`EMPTY` slot) while keeping at most 1 slot per cat.
6. **Given** the user taps the `CoinBadge` on Cafe Home, **Then** the Unified Cafe Drawer opens directly to the `Shop` sub-tab; tapping the `Streak` pill navigates to `Stats`; tapping the `HP` pill opens the `Cat Health Modal`.

---

### User Story 3 - Shop, Bag Inventory & Sick Cat (`0 HP`) Slot-Lock / Curing (Priority: P1)

Users spend earned Fish Coins in the `Shop` to buy `Cat Food` (`30` coins), `Normal Bait` (`75` coins), and `Premium Bait` (`150` coins), manage owned quantities in the `Bag`, and cure `SICK` (`0 HP`) cats caused by repeated post-grace Focus `Give Up` penalties (`-20 HP` each). A `SICK` cat occupying a Cafe slot stays visibly sick and locked in that slot until cured with `Cat Food`.

**Why this priority**: Item sinks (`Cat Food` and `Bait`) give Fish Coins real meaning, and the `SICK` slot-lock enforces meaningful consequences for abandoning Focus sessions without silently bypassing the penalty.

**Independent Test**: Purchase items in Shop while verifying balance boundaries; trigger 5 post-grace Give Ups (`-20 HP` each) to drop a slotted cat and an unassigned cat to `0 HP` (`SICK`); verify slot removal/swap and unassigned slot placement are blocked until `1` `Cat Food` restores the cat to `100 HP` (`HEALTHY`) and a healthy Cafe slot pose (`IDLE` or `SLEEP`).

**Acceptance Scenarios**:

1. **Given** the user has `150` Fish Coins in Wallet and `0` `Cat Food` in Bag, **When** the user buys `1` `Cat Food` (`30` coins) in the `Shop`, **Then** Wallet balance atomically decreases to `120` coins and `Cat Food` owned quantity increases to `1`.
2. **Given** the user's Wallet balance is less than an item's price (`60` coins < `75` coins for `Normal Bait`), **When** the user views or attempts to purchase that item, **Then** purchase is disallowed, Wallet balance remains `60`, and item quantity remains unchanged.
3. **Given** a companion cat in `CafeSlot 1` has `20 HP` and the user abandons an active Focus session after the `15`-second Grace Period (`GIVEN_UP`), **When** the session ends, **Then** the cat's HP drops by `20` to `0 HP`, its status becomes `SICK`, `CafeSlot 1` transitions to `SICK` and keeps the cat locked in Slot 1, and any attempt to remove or swap out that cat from Cafe, Catdex, or Cat Health Modal is rejected with a `"Cure before swapping"` cue.
4. **Given** an unassigned `SICK` (`0 HP`) cat exists in `Catdex` while `CafeSlot 2` is `EMPTY`, **When** the user tries to place that `SICK` cat into `CafeSlot 2`, **Then** placement is blocked until the cat is cured with `Cat Food`.
5. **Given** a `SICK` cat (`0 HP`, either in `CafeSlot 1` or unassigned) and `>= 1` `Cat Food` in `Bag`, **When** the user taps `Cure (1 Food)` in `Cat Health Modal`, `Catdex`, or `Bag`, **Then** `1` `Cat Food` is deducted, the cat's HP is restored to `100` (`HEALTHY`), and if it occupies a `CafeSlot`, that slot unlocks and returns to a healthy pose (`IDLE` or `SLEEP` at `50% / 50%` odds).

---

### User Story 4 - All-Cats-Sick Soft-Lock Recovery Eligibility & Settlement (Priority: P1)

The economy layer exposes companion eligibility across all owned cats so `Focus Session` (`002-pomodoro-timer`) requires a `HEALTHY` companion whenever at least one exists, and automatically enables **Solo Recovery Mode** (no companion required, Bait locked to `NONE`, Gacha disabled) whenever every owned cat is `SICK` (`0 HP`)—preventing a permanent soft-lock when `Cat Food` stock is `0` and `Wallet` balance is below `30` Fish Coins.

**Why this priority**: Because normal Focus sessions require a `HEALTHY` companion cat and `Cat Food` costs `30` coins, an unlucky or frustrated user who drops all owned cats to `0 HP` with `< 30` coins would otherwise be permanently soft-locked out of earning coins to cure their cats.

**Independent Test**: Set all owned cats to `SICK` (`0 HP`), `Cat Food` quantity to `0`, and `Wallet` to `0` coins; verify the eligibility policy reports Solo Recovery Mode active with Bait restricted to `NONE` and immediate-cure shortcut `false` (or `true` when `Cat Food >= 1` / `Wallet >= 30`), verify settling a `30`-minute Solo Recovery `COMPLETED` outcome credits `30` Fish Coins with `0%` Gacha drop, and verify buying + using `Cat Food` disables Solo Recovery Mode.

**Acceptance Scenarios**:

1. **Given** at least `1` owned cat is `HEALTHY` (`HP > 0`) and another owned cat is `SICK` (`0 HP`), **When** companion eligibility is evaluated, **Then** Solo Recovery Mode is inactive and only `HEALTHY` cats are eligible as the session companion (selecting a `SICK` cat is rejected with a cure-first prompt).
2. **Given** **all** owned cats are `SICK` (`0 HP`), `Cat Food` inventory is `0`, and `Wallet` balance is `< 30` Fish Coins (e.g., `0` coins), **When** companion eligibility is evaluated, **Then** the economy layer reports Solo Recovery Mode active with immediate-cure shortcut `false` and restricts selectable Bait strictly to `NONE`, allowing Focus to start without a companion.
3. **Given** a `30`-minute `FOCUS` session completes (`COMPLETED`) in **Solo Recovery Mode**, **When** economy settlement runs, **Then** `30` Fish Coins are credited to `Wallet` (`1` coin/minute), Gacha cat roll is skipped (`0%` drop, outcome `NONE`, `cat_id = NULL`), and `0` HP changes occur.
4. **Given** all owned cats are `SICK` (`0 HP`) AND the user holds `>= 1` `Cat Food` in `Bag` or `>= 30` Fish Coins in `Wallet`, **When** companion eligibility is evaluated, **Then** Solo Recovery Mode remains available (`NONE` bait, no Gacha) while the eligibility state exposes an immediate-cure shortcut flag (`canCureImmediately = true`) so `002-pomodoro-timer` can offer a quick path to `Bag`/`Shop` without blocking Focus start.
5. **Given** the user buys `1` `Cat Food` (`30` coins) using Solo Recovery earnings and cures `1` cat back to `100 HP` (`HEALTHY`), **When** companion eligibility is re-evaluated, **Then** Solo Recovery Mode clears immediately and the cured cat becomes eligible with full Bait and Gacha support restored.

---

### User Story 5 - Non-Production Debug Economy Controls (Priority: P2)

For internal verification and live academic demos, non-production debug controls in the Cafe feature allow granting `+500` Fish Coins or forcing the next eligible Gacha roll outcome without altering production economy constants or leaking into release builds.

**Why this priority**: Isolated debug helpers allow rapid demonstration and verification of Shop purchases, `Cat Food` curing, and all 3 Gacha rarities (`Mochi`, `Matcha`, `Yuzu`) during a short presentation without rigging production odds.

**Independent Test**: Verify debug demo controls (`+500 Fish Coins`, `Force Next Gacha Roll`) operate only in debug builds and remain absent in release builds while production economy tables remain unchanged.

**Acceptance Scenarios**:

1. **Given** the app is running in a non-production debug configuration, **When** the presenter triggers `+500 Fish Coins` or sets `Force Next Gacha Roll` (targeting a specific cat or no-cat result), **Then** the `Wallet` or next eligible Gacha engine outcome reflects the demo override without modifying production economy constants; in production builds, these demo controls are completely absent.

---

### Edge Cases

- **Duplicate Gacha Roll**: Rolling an already-owned species MUST NOT insert a second copy (`1` copy max per species) and MUST NOT refund Fish Coins or Bait cost.
- **Grace Period Cancel vs Post-Grace Give Up**: Cancelling a `FOCUS` session within the opening `15`-second Grace Period (`CANCEL`) incurs `0` HP penalty, refunds `1` bait unit if bait was consumed at Focus start, awards `0` coins, runs no Gacha roll, and records no `FocusSession` row. Giving up after `15` seconds (`GIVEN_UP`) deducts `-20` HP (clamped at `0`), does NOT refund consumed bait, awards `0` coins, runs no Gacha roll, and records a `GIVEN_UP` session row.
- **Post-Grace Give Up During Solo Recovery Focus**: Giving up after `15` seconds while in Solo Recovery Mode (no companion cat) awards `0` coins, skips Gacha, records `GIVEN_UP`, and applies no negative HP (all cats remain at `0 HP`).
- **Using `Cat Food` on a Full-HP Cat**: Attempting to use `Cat Food` on an owned cat whose HP is already `100` (`HEALTHY`) MUST be rejected without deducting `Cat Food` from Bag.
- **Using `Cat Food` on an Injured (`1–99 HP`) Cat**: An injured cat (`1–99 HP`, still `HEALTHY`) may optionally be healed back to `100 HP` with `1` `Cat Food` (`Heal (1 Food)`), whereas `SICK` (`0 HP`) cats show `Cure (1 Food)`.
- **Zero-Stock Bait or Cat Food**: Selecting Bait with `0` quantity or tapping `Cure` with `0` `Cat Food` MUST prevent the action and direct the user to `Shop` (or show `"Need 30 coins"` if Wallet `< 30`).
- **Single-Slot Uniqueness**: Moving a `HEALTHY` cat already placed in `CafeSlot 1` into `CafeSlot 2` atomically vacates `CafeSlot 1` (`EMPTY`) and occupies `CafeSlot 2` (`IDLE` or `SLEEP` at `50% / 50%` odds) so one cat never occupies two slots simultaneously.
- **Unassigned Companion Drops to `0 HP`**: If a user takes an unassigned `HEALTHY` cat (`Available` in `Catdex`) into Focus and gives up enough times to reach `0 HP`, that cat becomes `SICK` (`0 HP`), remains unassigned, appears in `Cat Health Modal` and `Catdex` with `Cure (1 Food)`, and cannot be placed into any Cafe slot until cured.
- **Tapping a `SICK` Cat in Cafe**: Tapping a `SICK` cat in a Cafe slot plays its `HISS` reaction with the sick reaction indicator without opening a cure dialog so the animation stays unobstructed (users cure via `Cat Health Modal`, `Catdex`, or `Bag`).

---

## Requirements *(mandatory)*

### Functional Requirements

#### 1. Economy Constants & Fish Coin Formula

- **FR-001**: System MUST centralize all production economy, gacha, HP, Grace Period, and item price constants in a single shared domain configuration with the exact MVP values below:

  | Constant | Locked MVP Value | Notes |
  | :--- | :--- | :--- |
  | Starter Wallet Balance | `150` Fish Coins | Sufficient to buy `1` `Premium Bait` (`150`), `2` `Normal Bait` (`75` each), or `5` `Cat Food` (`30` each) on launch |
  | `Cat Food` (`CAT_FOOD`) Price | `30` Fish Coins | Cures `SICK` (`0 HP`) or heals injured (`1–99 HP`) owned cat to `100 HP` (`HEALTHY`) |
  | `Normal Bait` (`NORMAL_BAIT`) Price | `75` Fish Coins | Increases Gacha drop chance during 1 `FOCUS` session |
  | `Premium Bait` (`PREMIUM_BAIT`) Price | `150` Fish Coins | Highest Gacha drop chance & rarity boost during 1 `FOCUS` session |
  | Focus Coin Earn Rate | `1` Fish Coin per completed Focus minute | Valid Focus range `25–300` min (`25–300` coins) |
  | Task Completion Bonus *(shared cross-feature)* | `+20` Fish Coins | Awarded by Tasks policy (`004-task-management`); credits the same singleton `Wallet` |
  | Opening Grace Period | `15` seconds | Free `CANCEL` window at start of `FOCUS` |
  | Post-Grace Give Up HP Penalty | `-20` HP | Applied to active `HEALTHY` companion cat, clamped at `0` |
  | Cat Max / Cured HP | `100` HP | Starter, newly unlocked, and cured/healed cats are set to `100 HP` |
  | Streak Gacha Bonus Cycle | `4` days (`+5%` / step) | `streakStep = (streakDays - 1) % 4` (`0` if `streakDays <= 0`): `+0%` Day 1, `+5%` Day 2, `+10%` Day 3, `+15%` Day 4, resets to `+0%` on Day 5 |

- **FR-002**: System MUST calculate Fish Coins earned for every session strictly from completed Focus duration and session outcome according to the settlement matrix below:

  | Mode | Outcome | Companion | Fish Coins Earned | Bait Effect | Cat HP Change | Gacha Roll |
  | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
  | `FOCUS` | `COMPLETED` | `HEALTHY` cat | `actual_duration_sec / 60` (`1` coin/min) | Consumed (`0` refund) | `0` | **Yes** (per bait tier) |
  | `FOCUS` | `COMPLETED` | None (Solo Recovery) | `actual_duration_sec / 60` (`1` coin/min) | Locked to `None` | `0` (all remain `0 HP`) | **No** (`0%`, `cat_id = NULL`) |
  | `FOCUS` | `CANCEL` (`<= 15s` Grace) | Any / None | `0` | Refund `+1` if selected | `0` | **No** (no session saved) |
  | `FOCUS` | `GIVEN_UP` (`> 15s`) | `HEALTHY` cat | `0` | Consumed (`0` refund) | `-20 HP` (min `0`) | **No** (`cat_id = NULL`) |
  | `FOCUS` | `GIVEN_UP` (`> 15s`) | None (Solo Recovery) | `0` | Locked to `None` | `0` | **No** (`cat_id = NULL`) |
  | `BREAK` | `COMPLETED` or `SKIPPED` | Any / None | `0` | Not allowed (`NULL`) | `0` | **No** (`cat_id = NULL`) |

#### 2. Gacha Probability Engine & Bait Rules

- **FR-003**: System MUST execute at most `1` Gacha roll per `COMPLETED` `FOCUS` session that ran with a `HEALTHY` companion cat, using the exact two-stage probability table and 4-day repeating Streak bonus below:
  - **4-Day Streak Drop Bonus**: For `streakDays >= 1`, `streakStep = (streakDays - 1) % 4` (`0` when `streakDays <= 0`). `streakBonus = streakStep * 5%` (`+0%` on Day 1/5/9..., `+5%` on Day 2/6/10..., `+10%` on Day 3/7/11..., `+15%` on Day 4/8/12..., resetting to `+0%` every 5th day).
  - **Effective Total Cat Drop**: `min(100%, baseDropChance + streakBonus)`. Stage 1 decides Cat Drop vs No Cat; Stage 2 selects rarity (`BASIC` / `EPIC` / `LEGENDARY`) using the conditional rarity weights below:

  | Bait Tier | Base Cat Drop (`Day 1/5`, `+0%`) | Day 2 (`+5%`) | Day 3 (`+10%`) | Day 4 Peak (`+15%`) | Conditional Rarity Given Drop (`BASIC` / `EPIC` / `LEGENDARY`) | Base Overall (`Day 1/5`): `Mochi` / `Matcha` / `Yuzu` | Peak Overall (`Day 4`): `Mochi` / `Matcha` / `Yuzu` |
  | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
  | **`NONE`** (`0` coins) | `20%` (`80%` No Cat) | `25%` | `30%` | `35%` (`65%` No Cat) | `70%` / `20%` / `10%` | `14.0%` / `4.0%` / `2.0%` | `24.5%` / `7.0%` / `3.5%` |
  | **`NORMAL_BAIT`** (`75` coins) | `45%` (`55%` No Cat) | `50%` | `55%` | `60%` (`40%` No Cat) | `60%` / `30%` / `10%` | `27.0%` / `13.5%` / `4.5%` | `36.0%` / `18.0%` / `6.0%` |
  | **`PREMIUM_BAIT`** (`150` coins) | `70%` (`30%` No Cat) | `75%` | `80%` | `85%` (`15%` No Cat) | `35%` / `40%` / `25%` | `24.5%` / `28.0%` / `17.5%` | `29.75%` / `34.0%` / `21.25%` |

- **FR-004**: System MUST treat all 3 species in `CatCatalog` as equally eligible within their rolled rarity tier regardless of whether the user already owns them (no pity removal or duplicate conversion):
  - If the rolled `cat_id` is **not** in `OwnedCat`, system MUST insert `1` new `OwnedCat` (`HEALTHY`, `100 HP`, `unlocked_time = completionEpochMs`) as `Available` (unassigned to any `CafeSlot`), record `cat_id` on `FocusSession`, and flag the Gacha outcome as `NEW`.
  - If the rolled `cat_id` is **already** in `OwnedCat`, system MUST NOT insert a second `OwnedCat` row, MUST NOT refund Fish Coins, MUST still record `cat_id` on `FocusSession`, and MUST flag the Gacha outcome as `DUPLICATE` (`"Already in Catdex!"`).
  - If stage 1 rolls No Cat, system MUST record `cat_id = NULL` on `FocusSession` and flag the Gacha outcome as `NONE`.
- **FR-005**: When `NORMAL_BAIT` or `PREMIUM_BAIT` is chosen for a `FOCUS` session, system MUST verify `owned_quantity >= 1` and atomically decrement `owned_quantity` by `1` when the Focus session starts; cancelling within the `15`-second Grace Period MUST atomically increment that item's `owned_quantity` by `1`.
- **FR-006**: System MUST strictly prohibit selecting `CAT_FOOD` as session bait and MUST strictly prohibit using any bait during `BREAK` sessions or Solo Recovery Focus sessions.

#### 3. Cat Health, `SICK` (`0 HP`) Slot Lock & `Cat Food` Curing

- **FR-007**: System MUST maintain the invariant `health_status = 'SICK' <-> health_point == 0` and `health_status = 'HEALTHY' <-> health_point in 1..100` across all `OwnedCat` rows.
- **FR-008**: When a `HEALTHY` companion cat suffers a post-grace `GIVEN_UP` penalty (`-20 HP`), system MUST update its `health_point` to `max(0, health_point - 20)`; if `health_point` reaches `0`, its `health_status` MUST become `SICK`, and if it currently occupies a `CafeSlot`, that `CafeSlot.status` MUST transition to `SICK` while keeping `owned_cat_id` bound to that slot.
- **FR-009**: System MUST enforce the **Sick Cat Slot Lock**:
  - A `SICK` (`0 HP`) cat occupying `CafeSlot 1..3` MUST remain in that slot and MUST NOT be removed, vacated, or swapped out for another cat until cured with `Cat Food`.
  - An unassigned `SICK` (`0 HP`) cat MUST NOT be placed into any `CafeSlot` (empty or occupied) until cured with `Cat Food`.
- **FR-010**: System MUST allow curing any `SICK` cat (`0 HP`) or healing any injured cat (`1–99 HP`) by consuming `1` `Cat Food` (`owned_quantity >= 1`) in an atomic transaction that decrements `Cat Food` `owned_quantity` by `1`, sets `health_point = 100` and `health_status = 'HEALTHY'`, and—if the cat occupies a `CafeSlot`—unlocks the slot and assigns a healthy pose (`IDLE` or `SLEEP` at `50% / 50%` odds per `FR-015`, re-enabling removal, swapping, companion selection, and healthy petting).
- **FR-011**: System MUST reject `Cat Food` usage when `owned_quantity == 0` or when the target cat already has `health_point == 100`.

#### 4. All-Cats-Sick Soft-Lock Recovery Policy (Solo Recovery Focus Mode)

- **FR-012**: System MUST expose a companion & recovery eligibility policy to `002-pomodoro-timer`: while the user owns **at least one** `HEALTHY` cat (`health_point > 0`), eligibility MUST require a `HEALTHY` companion and reject selecting any `SICK` (`0 HP`) cat (with a cure-first prompt).
- **FR-013**: When **all** unlocked cats in `OwnedCat` have `health_status == 'SICK'` (`0 HP`)—including the soft-lock case where `Cat Food` inventory is `0` and `Wallet` balance is `< 30` Fish Coins—the eligibility policy and settlement layer MUST automatically enable **Solo Recovery Focus Mode**:
  - Eligibility MUST allow starting `FOCUS` without a companion cat (`selectedCompanionCatId = null`, `isSoloRecoveryMode = true`), and expose `canCureImmediately = true` whenever `Cat Food >= 1` or `Wallet >= 30` so `002-pomodoro-timer` can offer a quick shortcut to `Bag`/`Shop` without blocking `START FOCUS`.
  - Settlement of a `COMPLETED` Solo Recovery Focus session MUST award `1` Fish Coin per completed Focus minute (`25–300` coins) so at least one `30`-minute session (or two `25`-minute sessions) restores enough coins to buy `Cat Food` (`30` coins).
  - During Solo Recovery Focus Mode, Bait eligibility MUST be locked to `NONE` and Gacha cat rolls MUST be disabled (`0%` drop, outcome `NONE`, `cat_id = NULL`) until at least `1` owned cat is cured to `HEALTHY`.
  - Settlement of a post-grace `GIVEN_UP` Solo Recovery Focus session MUST award `0` coins and keep all owned cats at `0 HP`.

#### 5. Cafe Home, Background Panning, Slot Placement, Unified Drawer & Demo Controls

- **FR-014**: Cafe Home MUST render the full-bleed horizontally pannable/scrollable cafe room backdrop (wider than the viewport) with smooth horizontal left/right drag panning clamped strictly to the room's left and right image edges (initial scroll position centered on the room/Slot 1), while keeping all floating HUD pills (`Streak`, `CoinBadge`, `HP`, `MENU`), bottom `FOCUS NOW` / active-timer CTA, and Bottom Navigation Bar fixed over the viewport, and preventing horizontal pan gestures from accidentally firing cat taps or empty-slot clicks.
- **FR-015**: Cafe Home MUST anchor the 3 fixed `CafeSlot`s (`1..3`) using normalized image-relative coordinates (`0..1`) so slots move in lockstep with the panning background, rendering:
  - `HEALTHY` cats: randomly assigned `IDLE` (`50%`) or `SLEEP` (`50%`, with untinted `Zzz` indicator) on Cafe Home entry or when a healthy cat is placed/cured into a slot (with first-launch starter slot seeded as `IDLE` per `001-core-architecture` and **no** `"Tap to pet!"` tutorial prompt), along with name and HP bar.
  - `SICK` (`0 HP`) cats: locked in `SICK` state (never entering healthy `SLEEP`) with blue-violet sick tint, untinted thermometer indicator, `SICK` lock badge, and HP bar at `0%`.
  - `EMPTY` slots: `+ Place cat` placeholder that opens `Catdex` pre-targeted to that `slot_number` on tap.
- **FR-016**: Tapping a `HEALTHY` awake cat in a Cafe slot MUST trigger a random posture-matched transient healthy reaction (`WASH_SIT`, `SCRATCH`, `MEOW_SIT`, or `YAWN` for sitting slots; `WASH_LIE` or `MEOW_LIE` for lying/resting slots) with floating hearts and subtle haptic feedback before returning to its base pose (without mutating persisted slot state under rapid taps); tapping a `HEALTHY` sleeping cat (`SLEEP`) MUST trigger no reaction or haptic; tapping a `SICK` cat in a Cafe slot MUST trigger its `HISS` reaction with the sick reaction indicator without opening a cure prompt dialog so the animation remains unobstructed.
- **FR-017**: Cafe Home MUST provide floating HUD controls exposing:
  - Top-left: `Streak` pill (navigates to `Stats`), `CoinBadge` (displays live Fish Coin balance; tapping opens Unified Cafe Drawer on `Shop`), and `HP` status pill (displays aggregate health summary such as `2/2 Healthy` or `1 Sick!`; tapping opens `Cat Health Modal`).
  - Top-right: single `MENU` button (with a sick-alert dot badge whenever at least `1` owned cat is `SICK`; tapping opens Unified Cafe Drawer on `Catdex` by default).
  - Bottom-center: `FOCUS NOW` CTA (or active timer return pill when a session is running or paused).
- **FR-018**: The Unified Cafe Drawer MUST contain 3 segmented sub-tabs:
  - **`Catdex`**: 3-column grid of all `CatCatalog` species showing unlocked cats (sprite, name, `RarityBadge`, `CatHpBar`, and status `Slot X` / `SICK` / `Available`) or locked silhouettes (`???` + rarity tier), supporting two-way `Place in Cafe` (from an empty slot tap or `Catdex`), `Swap` between `HEALTHY` cats, and `Remove` from a `HEALTHY` slot back to `Available` (`CafeSlot.status = EMPTY`) while enforcing single-slot uniqueness, disabled swap/remove with `"Cure before swapping"` for slotted `SICK` cats, and `Cure (1 Food)` for any `SICK` cat.
  - **`Shop`**: Displays current Fish Coin balance and all 3 `StoreItem`s (`Cat Food` `30`, `Normal Bait` `75`, `Premium Bait` `150`) with owned count, effect summary, and atomic `Buy` button (disabled when balance `< price`).
  - **`Bag`**: Displays only owned items (`owned_quantity > 0`) for scalability as new items are added, allowing `Cat Food` to be applied directly to any `SICK` or injured (`< 100 HP`) owned cat (and displaying an empty-bag card with an `Open Shop` shortcut when no items are owned).
- **FR-019**: `Cat Health Modal` (opened from the Cafe `HP` pill) MUST list all 3 `CafeSlot`s and any unassigned `SICK` cats with their `CatHpBar`, status, `"Cure before swapping"` indicator on locked `SICK` slots, and one-tap `Cure (1 Food)` / `Heal (1 Food)` (or `Buy Cat Food (30c)` shortcut when `Cat Food` quantity is `0`).
- **FR-020**: Any demo helpers (`+500 Fish Coins` and `Force Next Gacha Roll`) MUST exist strictly in non-production debug builds, MUST NOT modify production economy constants in shared config, and MUST be completely excluded from release builds.

---

### Key Entities

- **`CatCatalog`**: Fixed catalog of the 3 MVP cat species (`1`: `Mochi` [`BASIC`], `2`: `Matcha` [`EPIC`], `3`: `Yuzu` [`LEGENDARY`]) with visual animation metadata and rarity tier.
- **`OwnedCat`**: Player's unlocked species record (`owned_cat_id`, unique `cat_id`, `health_status` [`HEALTHY | SICK`], `health_point` [`0..100`], `unlocked_time`). Maximum 1 row per species.
- **`CafeSlot`**: Fixed 3-slot display roster (`slot_number` [`1..3`], optional unique `owned_cat_id`, `status` [`EMPTY | IDLE | SLEEP | SICK`]). Enforces 1 slot per cat and slot-lock while `SICK`.
- **`Wallet`**: Singleton currency store (`wallet_id = 1`, `fish_coin_balance >= 0`, seeded at `150`).
- **`StoreItem`**: Fixed 3-item catalog (`Cat Food` [`CAT_FOOD`, `30`], `Normal Bait` [`NORMAL_BAIT`, `75`], `Premium Bait` [`PREMIUM_BAIT`, `150`]).
- **`InventoryItem`**: 1:1 owned stock per `StoreItem` (`item_id`, unique `store_item_id`, `owned_quantity >= 0`, seeded at `0`).
- **`FocusSession`**: Persisted session log (`mode`, `outcome_status`, `planned_duration`, `actual_duration`, optional `item_id` restricted to bait types, optional rolled `cat_id`, `fish_coins_earned`).

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Deterministic and statistical verification across `10,000` simulated Gacha rolls per bait tier matches the locked drop table within `±1.5%` tolerance at both base/reset (`Day 1/5`: `NONE` `14.0% / 4.0% / 2.0% / 80.0%`; `NORMAL_BAIT` `27.0% / 13.5% / 4.5% / 55.0%`; `PREMIUM_BAIT` `24.5% / 28.0% / 17.5% / 30.0%`) and peak (`Day 4`: `35%` / `60%` / `85%` total cat drop), and `100%` of Focus coin calculations produce exact `actual_duration_seconds / 60` values (`25–300` coins) for completed Focus sessions and `0` coins for `CANCEL`, `GIVEN_UP`, and `BREAK`.
- **SC-002**: `100%` of Shop purchases, Bait deductions/refunds, and `Cat Food` cures execute atomically with zero negative Wallet balances and zero negative Inventory quantities under repeated or boundary inputs.
- **SC-003**: `100%` of slot-mutation operations block removing or swapping a `SICK` (`0 HP`) cat out of an occupied `CafeSlot` and block placing an unassigned `SICK` cat into an empty `CafeSlot` until cured to `100 HP` (`HEALTHY`).
- **SC-004**: `0` soft-lock states occur when all owned cats are `SICK` (`0 HP`), `Cat Food` stock is `0`, and Wallet balance is `0–29` Fish Coins; a user can complete a single `30`-minute Solo Recovery Focus session (`0%` Gacha, `None` bait), earn `30` Fish Coins, purchase `1` `Cat Food`, and restore a `HEALTHY` companion within `1` Focus cycle.
- **SC-005**: From Cafe Home, a user can reach any core management flow (`Catdex`, `Shop`, `Bag`, `Cat Health Modal`, or `Focus Session`) in at most `1` tap and cure a `SICK` cat or place an unlocked `HEALTHY` cat in at most `2` taps.
- **SC-006**: Release builds contain `0` demo economy controls, and production economy constants remain identical between debug and release configurations.

---

## Assumptions

- **Inherited Foundation (`001-core-architecture`)**: Database tables, triggers, initial seed structure (`Mochi` in Slot 1, `3` `StoreItem`s, `0` initial `InventoryItem` stock), pixel sprite mapping rules, and Light/Dark theme tokens are defined by `001-core-architecture/spec.md` and `ui-guidelines.md`. Under `003-cafe-catdex-economy`, the initial seed values are rebalanced to `150` starter Fish Coins and `StoreItem` prices `30` (`CAT_FOOD`), `75` (`NORMAL_BAIT`), and `150` (`PREMIUM_BAIT`), requiring a shared-contract seed-value sync in `PurrmodoroDatabase` (no schema or trigger changes) before implementation.
- **Scope & Feature Ownership Boundary (`003` vs `002`, `004` & `005`)**:
  - **`003-cafe-catdex-economy` owns (In Scope)**: Shared economy/gacha/health/recovery domain engines and repositories (Fish Coin earn formula, Gacha probability & 4-day Streak bonus calculation, Bait reservation/refund operations, HP penalty & `Cat Food` curing, `SICK` slot-lock, companion & Solo Recovery eligibility policy), all Cafe UI (`Cafe` Home panning, `CafeSlot` interactions, `Unified Cafe Drawer` [`Catdex`/`Shop`/`Bag`], `Cat Health Modal`), and non-production debug economy controls (`+500 Fish Coins`, `Force Next Gacha Roll`).
  - **`002-pomodoro-timer` owns (Out of Scope for `003`)**: All Focus-flow UI (`Focus Session` screen, mode switcher, duration picker, companion picker UI, bait selector chips, Solo Recovery banner UI, `15s` Grace `CANCEL` & `Hold-to-Give-Up` controls, and the `Session Complete + Gacha Modal` including coin reward display and Gacha reveal animation), active countdown & background timer execution, and persisting `FocusSession` rows on completion/give-up via `003`'s settlement contract.
  - **`004-task-management` owns (Out of Scope for `003`)**: Task & Tag CRUD and the `+20` Fish Coin anti-farm completion bonus (`max 3/day`), crediting the same singleton `Wallet` defined here.
  - **`005-statistics` / `FocusSession` Streak Input**: The `streakDays` count consumed by `003`'s Gacha Streak bonus is derived from consecutive local calendar days with `>= 1` `COMPLETED` `FOCUS` session in `FocusSession` history.
- **Currency & Item Scope**: MVP includes only the 3 fixed cat species (`Mochi`, `Matcha`, `Yuzu`), 3 fixed Cafe slots, and 3 fixed Store items; post-MVP additions (extra cat species, toys, multi-room cafe expansion) remain out of scope for `003-cafe-catdex-economy`.
- **Duplicate Roll Policy**: Because MVP only has 3 species and starter `Mochi` is pre-unlocked, rolling a duplicate species yields `"Already in Catdex!"` with no coin refund; Bait remains a probabilistic boost rather than a guaranteed new-cat token.
