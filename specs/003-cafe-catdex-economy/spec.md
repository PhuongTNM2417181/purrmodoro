# Feature Specification: Cat Cafe, Catdex & Gacha Economy (`003-cafe-catdex-economy`)

**Feature Branch**: `spec/003-cafe-catdex-economy` *(drafted on `spec/003-004-cafe-tasks`)*  
**Created**: 2026-12-16  
**Status**: Draft  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**Core Architecture**: [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](../001-core-architecture/ui-guidelines.md)  
**Issue Reference**: `#4` (`spec(cafe): write 003-cafe-catdex-economy spec, plan & tasks`)

**Input**: User description: "Chốt bảng tỉ lệ Gacha (None/Normal/Premium Bait), công thức tính Fish Coin theo thời lượng Focus, quy tắc khóa slot mèo SICK (0 HP), và cơ chế gỡ soft-lock khi tất cả mèo đều SICK mà ví không đủ 30 xu mua Cat Food."

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Earn Fish Coins & Discover Cats via Focus Gacha (Priority: P1)

When a user completes a Focus session accompanied by a healthy companion cat, they earn Fish Coins proportional to the completed Focus duration (`1` Fish Coin per Focus minute) and trigger a Gacha cat discovery roll whose drop rate and rarity odds depend on whether they spent `None`, `Normal Bait`, or `Premium Bait` at the start of the session.

**Why this priority**: The Focus-to-Coins-to-Gacha loop is the core motivational engine connecting productivity sessions with cat collection. Without exact, unambiguous coin formulas and probability tables, neither Pomodoro reward settlement nor the Shop/Gacha economy can be verified or balanced.

**Independent Test**: Simulate or complete Focus sessions across durations (`25m`, `30m`, `50m`, `120m`, `300m`) and across all 3 bait tiers (`None`, `Normal Bait`, `Premium Bait`), verifying exact Fish Coin payouts, bait deduction/refund rules, and all 3 Gacha outcomes (`New Cat`, `Duplicate Roll`, `No Cat Rolled`).

**Acceptance Scenarios**:

1. **Given** the user starts a `25`-minute Focus session with a `HEALTHY` companion cat and selects `None` bait, **When** the Focus session reaches `COMPLETED`, **Then** the user earns `25` Fish Coins (`1` coin/minute), their Wallet balance increases by `25`, and 1 Gacha roll executes under `NONE` odds (`10%` total cat drop: `7%` `Mochi`, `2%` `Matcha`, `1%` `Yuzu`; `90%` no cat).
2. **Given** the user owns `1` `Normal Bait` (`25` coins) or `1` `Premium Bait` (`50` coins) and selects it before starting a `50`-minute Focus session with a `HEALTHY` companion cat, **When** the session starts, **Then** `1` bait unit is deducted from Bag inventory; and **When** the session reaches `COMPLETED`, **Then** the user earns `50` Fish Coins and 1 Gacha roll executes using that bait tier's exact probability distribution (`25%` drop for `NORMAL_BAIT`, `40%` drop for `PREMIUM_BAIT`).
3. **Given** a `COMPLETED` Focus Gacha roll selects a species not yet in `Catdex` (`Matcha` or `Yuzu`), **When** rewards are settled, **Then** that species is unlocked at `HEALTHY` (`100 HP`) as `Available` (unassigned to any Cafe slot), existing Cafe slots remain unchanged, and the Session Complete modal displays the cat with a `NEW!` badge.
4. **Given** a `COMPLETED` Focus Gacha roll selects a species already owned (`Mochi`), **When** rewards are settled, **Then** no duplicate ownership record is created, `0` Fish Coins are refunded, and the Session Complete modal displays the cat with `"Already in Catdex!"`.
5. **Given** a user completes a `BREAK` session (`5–60` minutes) or skips a `BREAK` session, **When** the Break ends, **Then** `0` Fish Coins are awarded, `0` bait is consumed, no Gacha roll runs, and `0` HP is deducted.

---

### User Story 2 - Interactive Cat Cafe Home, Catdex Placement & Petting Reactions (Priority: P1)

On opening the app, the user lands on a full-bleed interactive Cat Cafe displaying 3 fixed slots, floating HUD pills (`Streak`, `Fish Coin` balance, `HP` summary, and `MENU`), and a prominent `FOCUS NOW` button. On first launch, starter cat `Mochi` (`BASIC`) is already relaxing in Slot 1 with `50` Fish Coins in the Wallet, and the user can pet placed cats, browse `Catdex`, and place, swap, or remove healthy cats across the 3 slots.

**Why this priority**: The Cat Cafe is the default Home screen and primary reward showcase; users need immediate emotional payoff on launch and clear controls to manage their visible Cafe roster.

**Independent Test**: Launch on a fresh state to verify Slot 1 has `Mochi` (`100 HP`, `IDLE`), Slots 2–3 are `EMPTY`, Wallet shows `50` Fish Coins, HUD shortcuts open `Stats`, `Shop`, `Cat Health Modal`, and `Unified Cafe Drawer` (`Catdex` by default), and tapping healthy vs sick cats triggers the specified reactions.

**Acceptance Scenarios**:

1. **Given** a freshly initialized offline state, **When** the user views the Cafe Home screen, **Then** Slot 1 displays `Mochi` (`BASIC`, `100 HP`, `IDLE`) with a subtle first-launch tap-to-pet prompt, Slots 2 and 3 show empty slot placeholders (`+ Place cat`), and the Wallet pill shows `50` Fish Coins.
2. **Given** the user taps an occupied `HEALTHY` cat in a Cafe slot, **When** the tap registers, **Then** the cat randomly plays one of its healthy reactions (`LICK_PAW`, `YAWN`, or `MEOW`) accompanied by floating heart particles and subtle tactile feedback.
3. **Given** the user taps the top-right `MENU` button on Cafe Home, **When** the Unified Cafe Drawer opens, **Then** it opens on the `Catdex` sub-tab showing all 3 MVP species (`Mochi`, `Matcha`, `Yuzu`), revealing unlocked cats with their rarity badge, HP bar, and status (`Slot X` / `SICK` / `Available`), while locked species appear as `???` silhouettes.
4. **Given** the user owns an unassigned `HEALTHY` cat (`Matcha`) and Slot 2 is `EMPTY` (or occupied by another `HEALTHY` cat), **When** the user selects `Place in Cafe` (or taps an empty `+` slot and picks `Matcha`), **Then** `Matcha` is assigned to that slot (`IDLE`) and removed from any previous slot only if moving from another `HEALTHY` slot, maintaining at most 1 slot per cat.
5. **Given** the user taps the `CoinBadge` on Cafe Home, **Then** the Unified Cafe Drawer opens directly to the `Shop` sub-tab; tapping the `Streak` pill navigates to `Stats`; tapping the `HP` pill opens the `Cat Health Modal`.

---

### User Story 3 - Shop, Bag Inventory & Sick Cat (`0 HP`) Slot-Lock / Curing (Priority: P1)

Users spend earned Fish Coins in the `Shop` to buy `Cat Food` (`30` coins), `Normal Bait` (`25` coins), and `Premium Bait` (`50` coins), manage owned quantities in the `Bag`, and cure `SICK` (`0 HP`) cats caused by repeated post-grace Focus `Give Up` penalties (`-20 HP` each). A `SICK` cat occupying a Cafe slot stays visibly sick and locked in that slot until cured with `Cat Food`.

**Why this priority**: Item sinks (`Cat Food` and `Bait`) give Fish Coins real meaning, and the `SICK` slot-lock enforces meaningful consequences for abandoning Focus sessions without silently bypassing the penalty.

**Independent Test**: Purchase items in Shop while verifying balance boundaries; trigger 5 post-grace Give Ups (`-20 HP` each) to drop a slotted cat and an unassigned cat to `0 HP` (`SICK`); verify slot removal/swap and unassigned slot placement are blocked until `1` `Cat Food` restores the cat to `100 HP` (`HEALTHY`) and `IDLE`.

**Acceptance Scenarios**:

1. **Given** the user has `50` Fish Coins in Wallet and `0` `Cat Food` in Bag, **When** the user buys `1` `Cat Food` (`30` coins) in the `Shop`, **Then** Wallet balance atomically decreases to `20` coins and `Cat Food` owned quantity increases to `1`.
2. **Given** the user's Wallet balance is less than an item's price (`20` coins < `25` coins for `Normal Bait`), **When** the user views or attempts to purchase that item, **Then** purchase is disallowed, Wallet balance remains `20`, and item quantity remains unchanged.
3. **Given** a companion cat in `CafeSlot 1` has `20 HP` and the user abandons an active Focus session after the `15`-second Grace Period (`GIVEN_UP`), **When** the session ends, **Then** the cat's HP drops by `20` to `0 HP`, its status becomes `SICK`, `CafeSlot 1` transitions to `SICK` and keeps the cat locked in Slot 1, and any attempt to remove or swap out that cat from Cafe, Catdex, or Cat Health Modal is rejected with a `"Cure before swapping"` cue.
4. **Given** an unassigned `SICK` (`0 HP`) cat exists in `Catdex` while `CafeSlot 2` is `EMPTY`, **When** the user tries to place that `SICK` cat into `CafeSlot 2`, **Then** placement is blocked until the cat is cured with `Cat Food`.
5. **Given** a `SICK` cat (`0 HP`, either in `CafeSlot 1` or unassigned) and `>= 1` `Cat Food` in `Bag`, **When** the user taps `Cure (1 Food)` in `Cat Health Modal`, `Catdex`, `Bag`, or the sick-cat tap prompt, **Then** `1` `Cat Food` is deducted, the cat's HP is restored to `100` (`HEALTHY`), and if it occupies a `CafeSlot`, that slot unlocks and returns to `IDLE`.

---

### User Story 4 - All-Cats-Sick Soft-Lock Recovery via Solo Recovery Focus (Priority: P1)

If every cat the user owns drops to `0 HP` (`SICK`) while the user has `0` `Cat Food` in their Bag and fewer than `30` Fish Coins in their Wallet, the user can still start a Focus session in **Solo Recovery Mode** (with no companion cat attached) to earn `1` Fish Coin per Focus minute—while Bait and Gacha rolls remain disabled—until they afford `Cat Food` (`30` coins) and cure a cat.

**Why this priority**: Because normal Focus sessions require a `HEALTHY` companion cat and `Cat Food` costs `30` coins, an unlucky or frustrated user who drops all owned cats to `0 HP` with `< 30` coins would otherwise be permanently soft-locked out of earning coins to cure their cats.

**Independent Test**: Set all owned cats to `SICK` (`0 HP`), `Cat Food` quantity to `0`, and Wallet to `0` coins; verify normal companion selection is unavailable, `Solo Recovery Focus` starts cleanly without a companion, Bait is locked to `None`, completing a `30`-minute Focus session awards `30` Fish Coins with `0%` Gacha drop, and buying + using `Cat Food` unlocks normal companion Focus and Gacha.

**Acceptance Scenarios**:

1. **Given** at least `1` owned cat is `HEALTHY` (`HP > 0`) and another owned cat is `SICK` (`0 HP`), **When** the user opens Focus companion selection, **Then** only `HEALTHY` cats may be selected as the session companion; selecting a `SICK` cat prompts the user to cure it first.
2. **Given** **all** owned cats are `SICK` (`0 HP`), `Cat Food` inventory is `0`, and Wallet balance is `< 30` Fish Coins (e.g., `0` coins), **When** the user opens `Focus Session`, **Then** the screen enters **Solo Recovery Mode** displaying `"All cats are resting — Focus solo to earn Fish Coins for Cat Food!"`, locks Bait selection to `None`, and allows `START FOCUS` to begin without blocking the user.
3. **Given** the user completes a `30`-minute Focus session in **Solo Recovery Mode**, **When** the session finishes as `COMPLETED`, **Then** `30` Fish Coins are credited to Wallet (`1` coin/minute), Gacha cat roll is skipped (`0%` drop, `cat_id = NULL`), and the Session Complete modal reminds the user they can now buy `Cat Food` in the Shop to cure a cat.
4. **Given** all owned cats are `SICK` (`0 HP`) AND the user already holds `>= 1` `Cat Food` in `Bag` or `>= 30` Fish Coins in `Wallet`, **When** the user opens `Focus Session`, **Then** the screen shows a quick `"Cure a cat first"` shortcut to Bag/Shop so they can restore a companion immediately, while still allowing Solo Recovery Focus (`None` bait, no Gacha) if they choose to focus solo anyway.
5. **Given** the user buys `1` `Cat Food` (`30` coins) using Solo Recovery earnings and cures `1` cat back to `100 HP` (`HEALTHY`), **When** the user returns to `Focus Session`, **Then** Solo Recovery Mode clears immediately and the cured cat becomes selectable with full Bait and Gacha eligibility restored.

---

### User Story 5 - Gacha Reveal Presentation & Non-Production Demo Controls (Priority: P2)

Upon completing a Focus session with Gacha eligibility, the Session Complete modal builds anticipation before revealing the rolled cat outcome (`NEW!`, `Already in Catdex!`, or `No Cat Rolled`). For internal verification and live academic demos, non-production debug controls allow granting `+500` Fish Coins or forcing the next Gacha roll outcome without altering production economy constants or leaking into release builds.

**Why this priority**: The reveal sequence elevates player delight when discovering rare cats (`Matcha`, `Yuzu`), while isolated debug helpers allow rapid demonstration of Shop purchases, curing, and all 3 Gacha rarities during a short presentation without rigging production odds.

**Independent Test**: Trigger Session Complete with Gacha enabled to observe the anticipation-to-reveal transition for all 3 outcomes; verify debug demo controls (`+500 Fish Coins`, `Force Next Gacha Roll`) work only in debug builds and remain absent in release builds while production economy tables remain unchanged.

**Acceptance Scenarios**:

1. **Given** a `COMPLETED` Focus session triggers a Gacha roll, **When** the Session Complete modal appears, **Then** it plays a brief anticipation animation (~1–1.5 seconds) before revealing the final outcome (`New Cat` with `NEW!` badge, `Duplicate Roll` with `"Already in Catdex!"`, or `No Cat Rolled`).
2. **Given** the app is running in a non-production debug configuration, **When** the presenter triggers `+500 Fish Coins` or sets `Force Next Gacha Roll` (targeting a specific cat or no-cat result), **Then** the Wallet or next eligible Gacha outcome reflects the demo override without modifying production economy constants; in production builds, these demo controls are completely absent.

---

### Edge Cases

- **Duplicate Gacha Roll**: Rolling an already-owned species MUST NOT insert a second copy (`1` copy max per species) and MUST NOT refund Fish Coins or Bait cost.
- **Grace Period Cancel vs Post-Grace Give Up**: Cancelling a `FOCUS` session within the opening `15`-second Grace Period (`CANCEL`) incurs `0` HP penalty, refunds `1` bait unit if bait was consumed at Focus start, awards `0` coins, runs no Gacha roll, and records no `FocusSession` row. Giving up after `15` seconds (`GIVEN_UP`) deducts `-20` HP (clamped at `0`), does NOT refund consumed bait, awards `0` coins, runs no Gacha roll, and records a `GIVEN_UP` session row.
- **Post-Grace Give Up During Solo Recovery Focus**: Giving up after `15` seconds while in Solo Recovery Mode (no companion cat) awards `0` coins, skips Gacha, records `GIVEN_UP`, and applies no negative HP (all cats remain at `0 HP`).
- **Using `Cat Food` on a Full-HP Cat**: Attempting to use `Cat Food` on an owned cat whose HP is already `100` (`HEALTHY`) MUST be rejected without deducting `Cat Food` from Bag.
- **Using `Cat Food` on an Injured (`1–99 HP`) Cat**: An injured cat (`1–99 HP`, still `HEALTHY`) may optionally be healed back to `100 HP` with `1` `Cat Food` (`Heal (1 Food)`), whereas `SICK` (`0 HP`) cats show `Cure (1 Food)`.
- **Zero-Stock Bait or Cat Food**: Selecting Bait with `0` quantity or tapping `Cure` with `0` `Cat Food` MUST prevent the action and direct the user to `Shop` (or show `"Need 30 coins"` if Wallet `< 30`).
- **Single-Slot Uniqueness**: Moving a `HEALTHY` cat already placed in `CafeSlot 1` into `CafeSlot 2` atomically vacates `CafeSlot 1` (`EMPTY`) and occupies `CafeSlot 2` (`IDLE`) so one cat never occupies two slots simultaneously.
- **Unassigned Companion Drops to `0 HP`**: If a user takes an unassigned `HEALTHY` cat (`Available` in `Catdex`) into Focus and gives up enough times to reach `0 HP`, that cat becomes `SICK` (`0 HP`), remains unassigned, appears in `Cat Health Modal` and `Catdex` with `Cure (1 Food)`, and cannot be placed into any Cafe slot until cured.
- **Tapping a `SICK` Cat in Cafe**: Tapping a `SICK` cat in a Cafe slot plays its `FERAL` reaction with the sick reaction indicator and opens a prompt to cure it (`Cure (1 Food)` if owned, or `Buy Cat Food (30c)` in Shop if not).

---

## Requirements *(mandatory)*

### Functional Requirements

#### 1. Economy Constants & Fish Coin Formula

- **FR-001**: System MUST centralize all production economy, gacha, HP, Grace Period, and item price constants in a single shared domain configuration with the exact MVP values below:

  | Constant | Locked MVP Value | Notes |
  | :--- | :--- | :--- |
  | Starter Wallet Balance | `50` Fish Coins | Sufficient to buy `1` `Premium Bait` (`50`), `2` `Normal Bait` (`25` each), or `1` `Cat Food` (`30`) on launch |
  | `Cat Food` (`CAT_FOOD`) Price | `30` Fish Coins | Cures `SICK` (`0 HP`) or heals injured (`1–99 HP`) owned cat to `100 HP` (`HEALTHY`) |
  | `Normal Bait` (`NORMAL_BAIT`) Price | `25` Fish Coins | Increases Gacha drop chance during 1 `FOCUS` session |
  | `Premium Bait` (`PREMIUM_BAIT`) Price | `50` Fish Coins | Highest Gacha drop chance & rarity boost during 1 `FOCUS` session |
  | Focus Coin Earn Rate | `1` Fish Coin per completed Focus minute | Valid Focus range `25–300` min (`25–300` coins) |
  | Task Completion Bonus *(shared cross-feature)* | `+20` Fish Coins | Awarded by Tasks policy (`004-task-management`); credits the same singleton `Wallet` |
  | Opening Grace Period | `15` seconds | Free `CANCEL` window at start of `FOCUS` |
  | Post-Grace Give Up HP Penalty | `-20` HP | Applied to active `HEALTHY` companion cat, clamped at `0` |
  | Cat Max / Cured HP | `100` HP | Starter, newly unlocked, and cured/healed cats are set to `100 HP` |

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

- **FR-003**: System MUST execute at most `1` Gacha roll per `COMPLETED` `FOCUS` session that ran with a `HEALTHY` companion cat, using the exact two-stage probability table below (where stage 1 determines whether a cat drops vs No Cat, and stage 2 determines rarity among `BASIC`, `EPIC`, and `LEGENDARY`):

  | Bait Tier | No Cat (`%`) | Total Cat Drop (`%`) | Conditional Rarity Given Drop (`BASIC` / `EPIC` / `LEGENDARY`) | Exact Overall Drop: `Mochi` (`BASIC`, `#1`) | Exact Overall Drop: `Matcha` (`EPIC`, `#2`) | Exact Overall Drop: `Yuzu` (`LEGENDARY`, `#3`) |
  | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
  | **`NONE`** (No Bait) | `90%` | `10%` | `70%` / `20%` / `10%` | `7%` | `2%` | `1%` |
  | **`NORMAL_BAIT`** | `75%` | `25%` | `64%` / `28%` / `8%` | `16%` | `7%` | `2%` |
  | **`PREMIUM_BAIT`** | `60%` | `40%` | `40%` / `40%` / `20%` | `16%` | `16%` | `8%` |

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
- **FR-010**: System MUST allow curing any `SICK` cat (`0 HP`) or healing any injured cat (`1–99 HP`) by consuming `1` `Cat Food` (`owned_quantity >= 1`) in an atomic transaction that decrements `Cat Food` `owned_quantity` by `1`, sets `health_point = 100` and `health_status = 'HEALTHY'`, and—if the cat occupies a `CafeSlot`—sets `CafeSlot.status = 'IDLE'` (re-enabling removal, swapping, companion selection, and healthy petting).
- **FR-011**: System MUST reject `Cat Food` usage when `owned_quantity == 0` or when the target cat already has `health_point == 100`.

#### 4. All-Cats-Sick Soft-Lock Recovery (Solo Recovery Focus Mode)

- **FR-012**: While the user owns **at least one** `HEALTHY` cat (`health_point > 0`), system MUST require selecting a `HEALTHY` cat as the Focus companion and MUST block selecting any `SICK` (`0 HP`) cat (prompting the user to cure it first).
- **FR-013**: When **all** unlocked cats in `OwnedCat` have `health_status == 'SICK'` (`0 HP`)—including the soft-lock case where `Cat Food` inventory is `0` and `Wallet` balance is `< 30` Fish Coins—system MUST automatically enable **Solo Recovery Focus Mode**:
  - Focus sessions MUST be allowed to start without a companion cat (`selectedCompanionCatId = null`) and display a clear recovery banner (`"All cats are resting — Focus solo to earn Fish Coins for Cat Food!"`).
  - If the user already has `>= 1` `Cat Food` in Bag or `>= 30` Fish Coins in Wallet while all cats are `SICK`, system MUST additionally surface a direct `"Cure a cat first"` action leading to Bag/Shop without blocking `START FOCUS`.
  - Completing a Solo Recovery Focus session MUST award `1` Fish Coin per completed Focus minute (`25–300` coins) so at least one `30`-minute session (or two `25`-minute sessions) restores enough coins to buy `Cat Food` (`30` coins).
  - During Solo Recovery Focus Mode, Bait selection MUST be locked to `None` and Gacha cat rolls MUST be disabled (`0%` drop, `cat_id = NULL`) until at least `1` owned cat is cured to `HEALTHY`.
  - Giving up after the `15`-second Grace Period in Solo Recovery Focus Mode MUST record `GIVEN_UP`, award `0` coins, and keep all owned cats at `0 HP`.

#### 5. Cafe Home, Unified Cafe Drawer (`Catdex` / `Shop` / `Bag`), Cat Health Modal & Demo Controls

- **FR-014**: Cafe Home MUST render the horizontally pannable cafe backdrop with 3 fixed `CafeSlot`s (`1..3`) positioned via normalized image-relative coordinates (`0..1`), displaying `HEALTHY` cats (`IDLE` or `SLEEP` pose with name and HP bar), `SICK` cats (blue-violet sick tint, untinted thermometer indicator, `SICK` lock badge, and HP bar at `0%`), and `EMPTY` slots (`+ Place cat` trigger).
- **FR-015**: Tapping a `HEALTHY` cat in a Cafe slot MUST trigger a random healthy reaction (`LICK_PAW`, `YAWN`, or `MEOW`) with floating hearts and subtle haptic feedback; tapping a `SICK` cat in a Cafe slot MUST trigger its `FERAL` reaction with the sick reaction indicator and prompt the user to cure it (`Cure (1 Food)` or open Shop to buy `Cat Food`).
- **FR-016**: Cafe Home MUST provide floating HUD controls exposing:
  - Top-left: `Streak` pill (navigates to `Stats`), `CoinBadge` (displays live Fish Coin balance; tapping opens Unified Cafe Drawer on `Shop`), and `HP` status pill (displays aggregate health summary such as `2/2 Healthy` or `1 Sick!`; tapping opens `Cat Health Modal`).
  - Top-right: single `MENU` button (with a sick-alert dot badge whenever at least `1` owned cat is `SICK`; tapping opens Unified Cafe Drawer on `Catdex` by default).
  - Bottom-center: `FOCUS NOW` CTA (or active timer return pill when a session is running or paused).
- **FR-017**: The Unified Cafe Drawer MUST contain 3 segmented sub-tabs:
  - **`Catdex`**: 3-column grid of all `CatCatalog` species showing unlocked cats (sprite, name, `RarityBadge`, `CatHpBar`, and status `Slot X` / `SICK` / `Available`) or locked silhouettes (`???` + rarity tier), with `Place in Cafe` / `Swap` / `Remove` actions for `HEALTHY` cats, disabled swap/remove with `"Cure before swapping"` for slotted `SICK` cats, and `Cure (1 Food)` for any `SICK` cat.
  - **`Shop`**: Displays current Fish Coin balance and all 3 `StoreItem`s (`Cat Food` `30`, `Normal Bait` `25`, `Premium Bait` `50`) with owned count, effect summary, and atomic `Buy` button (disabled when balance `< price`).
  - **`Bag`**: Displays owned quantities (`owned_quantity`) for `Cat Food`, `Normal Bait`, and `Premium Bait`, allowing `Cat Food` to be applied directly to any `SICK` or injured (`< 100 HP`) owned cat.
- **FR-018**: `Cat Health Modal` (opened from the Cafe `HP` pill) MUST list all 3 `CafeSlot`s and any unassigned `SICK` cats with their `CatHpBar`, status, `"Cure before swapping"` indicator on locked `SICK` slots, and one-tap `Cure (1 Food)` / `Heal (1 Food)` (or `Buy Cat Food (30c)` shortcut when `Cat Food` quantity is `0`).
- **FR-019**: The Session Complete + Gacha Modal MUST display Fish Coins earned (`+XX`) and support all 3 Gacha outcomes (`NEW!`, `Already in Catdex!`, and `No Cat Rolled`) plus Solo Recovery completion messaging, preceded by an anticipation-to-reveal transition when a Gacha roll ran.
- **FR-020**: Any demo helpers (`+500 Fish Coins` and `Force Next Gacha Roll`) MUST exist strictly in non-production debug builds, MUST NOT modify production economy constants in shared config, and MUST be completely excluded from release builds.

---

### Key Entities

- **`CatCatalog`**: Fixed catalog of the 3 MVP cat species (`1`: `Mochi` [`BASIC`], `2`: `Matcha` [`EPIC`], `3`: `Yuzu` [`LEGENDARY`]) with visual animation metadata and rarity tier.
- **`OwnedCat`**: Player's unlocked species record (`owned_cat_id`, unique `cat_id`, `health_status` [`HEALTHY | SICK`], `health_point` [`0..100`], `unlocked_time`). Maximum 1 row per species.
- **`CafeSlot`**: Fixed 3-slot display roster (`slot_number` [`1..3`], optional unique `owned_cat_id`, `status` [`EMPTY | IDLE | SLEEP | SICK`]). Enforces 1 slot per cat and slot-lock while `SICK`.
- **`Wallet`**: Singleton currency store (`wallet_id = 1`, `fish_coin_balance >= 0`, seeded at `50`).
- **`StoreItem`**: Fixed 3-item catalog (`Cat Food` [`CAT_FOOD`, `30`], `Normal Bait` [`NORMAL_BAIT`, `25`], `Premium Bait` [`PREMIUM_BAIT`, `50`]).
- **`InventoryItem`**: 1:1 owned stock per `StoreItem` (`item_id`, unique `store_item_id`, `owned_quantity >= 0`, seeded at `0`).
- **`FocusSession`**: Persisted session log (`mode`, `outcome_status`, `planned_duration`, `actual_duration`, optional `item_id` restricted to bait types, optional rolled `cat_id`, `fish_coins_earned`).

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Deterministic and statistical verification across `10,000` simulated Gacha rolls per bait tier matches the locked drop table within `±1.5%` tolerance (`NONE`: `7% / 2% / 1% / 90%`; `NORMAL_BAIT`: `16% / 7% / 2% / 75%`; `PREMIUM_BAIT`: `16% / 16% / 8% / 60%`), and `100%` of Focus coin calculations produce exact `actual_duration_seconds / 60` values (`25–300` coins) for completed Focus sessions and `0` coins for `CANCEL`, `GIVEN_UP`, and `BREAK`.
- **SC-002**: `100%` of Shop purchases, Bait deductions/refunds, and `Cat Food` cures execute atomically with zero negative Wallet balances and zero negative Inventory quantities under repeated or boundary inputs.
- **SC-003**: `100%` of slot-mutation operations block removing or swapping a `SICK` (`0 HP`) cat out of an occupied `CafeSlot` and block placing an unassigned `SICK` cat into an empty `CafeSlot` until cured to `100 HP` (`HEALTHY`).
- **SC-004**: `0` soft-lock states occur when all owned cats are `SICK` (`0 HP`), `Cat Food` stock is `0`, and Wallet balance is `0–29` Fish Coins; a user can complete a single `30`-minute Solo Recovery Focus session (`0%` Gacha, `None` bait), earn `30` Fish Coins, purchase `1` `Cat Food`, and restore a `HEALTHY` companion within `1` Focus cycle.
- **SC-005**: From Cafe Home, a user can reach any core management flow (`Catdex`, `Shop`, `Bag`, `Cat Health Modal`, or `Focus Session`) in at most `1` tap and cure a `SICK` cat or place an unlocked `HEALTHY` cat in at most `2` taps.
- **SC-006**: Release builds contain `0` demo economy controls, and production economy constants remain identical between debug and release configurations.

---

## Assumptions

- **Inherited Foundation (`001-core-architecture`)**: Database tables, triggers, initial seed data (`Mochi` in Slot 1, `50` starter Fish Coins, `3` `StoreItem`s priced `30`/`25`/`50`, `0` initial `InventoryItem` stock), pixel sprite mapping rules, and Light/Dark theme tokens are already defined by `001-core-architecture/spec.md` and `ui-guidelines.md`.
- **Cross-Feature Boundaries (`002-pomodoro-timer` & `004-task-management`)**:
  - `002-pomodoro-timer` owns countdown timing, background execution, the `15`-second Grace Period timer detection, Hold-to-Give-Up confirmation, and hosting the Session Complete modal; it delegates coin calculation, bait deduction/refund, Gacha rolling, and companion HP penalties to the rules and shared repositories specified here.
  - `004-task-management` owns Task CRUD and the `+20` Fish Coin anti-farm completion bonus (`max 3/day`), crediting the same singleton `Wallet` defined here.
- **Currency & Item Scope**: MVP includes only the 3 fixed cat species (`Mochi`, `Matcha`, `Yuzu`), 3 fixed Cafe slots, and 3 fixed Store items; post-MVP additions (extra cat species, toys, multi-room cafe expansion) remain out of scope for `003-cafe-catdex-economy`.
- **Duplicate Roll Policy**: Because MVP only has 3 species and starter `Mochi` is pre-unlocked, rolling a duplicate species yields `"Already in Catdex!"` with no coin refund; Bait remains a probabilistic boost rather than a guaranteed new-cat token.
