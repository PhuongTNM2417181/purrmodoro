# Phase 0 Research & Architectural Decisions (`003-cafe-catdex-economy`)

**Feature**: [`spec.md`](./spec.md) | **Date**: 2026-12-16 | **Branch**: `spec/003-cafe-catdex-economy` *(drafted on `spec/003-004-cafe-tasks`)*

This document consolidates every architectural, data-integrity, KMP-readiness, and UI-interaction decision needed to implement `003-cafe-catdex-economy` cleanly without ambiguity.

---

## 1. Atomic Multi-Table Economy & Cafe Mutations

- **Decision**: Execute all multi-entity economy and Cafe mutations (`buyItem`, `reserveBait`, `refundBait`, `cureOrHealCat`, `placeOrSwapCat`, `applyGiveUpPenalty`, and `settleFocusCompletion`) inside Room `database.withTransaction { ... }` blocks inside `RoomEconomyRepository` and `RoomCafeRepository`.
- **Rationale**:
  - Buying an item updates `Wallet` (`deductCoinsIfSufficient`) and `InventoryItem` (`incrementByStoreItemId`); if either check fails, the transaction rolls back so `Wallet` and `InventoryItem` never diverge.
  - Curing a `SICK` cat updates `InventoryItem` (`decrementIfAvailable`), `OwnedCat` (`health_point = 100`, `health_status = 'HEALTHY'`), and `CafeSlot` (`status = 'IDLE' | 'SLEEP'`) atomically.
  - Moving an already-slotted `HEALTHY` cat into another slot must clear the source `CafeSlot` before assigning the destination `CafeSlot` inside a single transaction so the `UNIQUE(owned_cat_id)` index on `CafeSlot` is never violated mid-move, and SQLite triggers `trg_cafe_slot_prevent_remove_sick_cat` / `trg_cafe_slot_prevent_place_sick_cat` remain enforced as hard DB safety nets.
- **Alternatives considered**:
  - *Sequential non-transactional DAO calls*: Rejected because a failure or cancellation between updating `Wallet` and `InventoryItem` (or clearing source slot and occupying target slot) could leave partial state or trigger `SQLiteConstraintException`.

---

## 2. Pure-Kotlin Domain Engines & Deterministic Testing (`KMP/iOS-Ready`)

- **Decision**: Place `EconomyConfig`, `CoinRewardCalculator`, `GachaEngine`, and `CompanionEligibilityPolicy` in `com.purrmodoro.app.domain.model` / `com.purrmodoro.app.domain.economy` with **zero** `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports. Inject `Random` into `GachaEngine` (with `Random.Default` as the default and a debug-only forced outcome hook in `AppContainer` / `GachaEngine`).
- **Rationale**:
  - Satisfies Constitution §Tech Stack KMP/iOS-Ready guardrails and SC-003 of `001-core-architecture`.
  - Allows `GachaEngineTest` and `CoinRewardCalculatorTest` to run on the JVM (`testDebugUnitTest`) in milliseconds with both deterministic boundary rolls (`nextDouble` / seeded `Random`) and `10,000`-trial statistical verification within `±1.5%` for both `Day 1/5` (`20% / 45% / 70%`) and `Day 4` (`35% / 60% / 85%`).
- **Alternatives considered**:
  - *Embedding Gacha/coin logic inside ViewModels or Android repositories*: Rejected because it violates MVVM separation, blocks pure JVM unit testing, and breaks KMP portability.

---

## 3. 4-Day Streak Cycle Timing & Boundary Evaluation

- **Decision**: Compute the Streak drop bonus purely from `streakDays: Int`:
  - `streakStep = if (streakDays <= 0) 0 else (streakDays - 1) % 4`
  - `streakBonusChance = streakStep * 0.05` (`0.00` on Day 1/5/9..., `0.05` on Day 2/6/10..., `0.10` on Day 3/7/11..., `0.15` on Day 4/8/12...).
  - `effectiveDropChance = (baseDropChance + streakBonusChance).coerceAtMost(1.0)`.
  - When `002-pomodoro-timer` invokes `GachaEngine.roll(...)` at Focus completion, `streakDays` MUST be evaluated **inclusive of the just-completed `FOCUS` session** so the first completed Focus session of Day 4 immediately benefits from the Day 4 `+15%` peak bonus.
- **Rationale**:
  - Prevents off-by-one confusion where Day 4's first Focus session would still receive Day 3's `+10%` bonus.
  - Pure integer arithmetic requires no `java.time` or `Context`, keeping `GachaEngine` 100% pure Kotlin.
- **Alternatives considered**:
  - *Evaluating `streakDays` before recording the current day's Focus session*: Rejected because a user looking at `"4d"` Streak after completing a session would expect Day 4's bonus, not Day 3's.

---

## 4. Full-Bleed Horizontal Cafe Panning & Image-Relative Slot Anchors

- **Decision**: Render `cafe_bg.png` (`SpriteKey.BG_CAFE`, `FilterQuality.None`) inside a horizontally scrollable container (`horizontalScroll(rememberScrollState())`, clamped natively to image width) whose initial scroll offset centers the viewport on the room / Slot 1 (`Mochi`). Inside the scrollable canvas, overlay a `BoxWithConstraints` matching the exact rendered image dimensions and place `CafeSlot 1..3` using normalized `(anchorX, anchorY)` fractions (`0f..1f`) of the rendered `cafe_bg.png` bounds. Keep floating HUD pills (`Streak`, `CoinBadge`, `HP`, `MENU` with `statusBarsPadding()` + `displayCutoutPadding()`) and the bottom `FOCUS NOW` / active-timer CTA in an outer non-scrolling `Box`.
- **Rationale**:
  - Image-relative normalized positioning keeps cats aligned with rugs/floor spots across narrow (`360.dp`) and wide (`412.dp+`) screens (`ui-guidelines.md` §5.3).
  - Compose's `horizontalScroll` automatically arbitrates pointer slop so horizontal panning gestures never misfire `clickable` cat taps or `+ Place cat` slot clicks.
  - Keeping HUD and Bottom Navigation outside the scroll container guarantees they stay anchored at all scroll positions.
- **Alternatives considered**:
  - *Screen-percentage positioning or raw `pointerInput` drag math*: Rejected because screen percentages shift cats off floor rugs across aspect ratios, and custom drag handlers risk gesture conflicts with child tap targets.

---

## 5. Healthy `50% IDLE / 50% SLEEP` Slot Pose Assignment & Transient Petting State

- **Decision**:
  - Keep `CafeSlotEntity.status` persisted in Room (`EMPTY`, `IDLE`, `SLEEP`, `SICK`).
  - First-launch DB seed continues placing `Mochi` in Slot 1 as `IDLE` (`001-core-architecture`).
  - Whenever the user enters `CafeScreen` (via `CafeViewModel` initialization / entry refresh) or places/cures a `HEALTHY` cat into a `CafeSlot`, assign each occupied `HEALTHY` slot either `IDLE` (`50%`) or `SLEEP` (`50%`) via an injectable `Random` in `CafeRepository` / `CafeViewModel` (never touching `SICK` or `EMPTY` slots).
  - Keep tap-to-pet animations (`LICK_PAW`, `YAWN`, `MEOW` for `HEALTHY`; `FERAL` for `SICK`) strictly as transient in-memory UI state in `CafeUiState` (`activePetReactions: Map<Int, PetReactionState>`), automatically clearing after `~1.2s` using a per-slot coroutine `Job` (cancelling any previous reaction timer on rapid repeat taps so persisted DB state is never corrupted).
- **Rationale**:
  - Persisting `IDLE`/`SLEEP` in `CafeSlot` keeps Room and `CafeUiState` consistent across drawer openings while refreshing naturally on Cafe Home entry and slot placement/cure.
  - Keeping petting animations transient in `CafeUiState` avoids unnecessary Room writes on every tap (`ui-guidelines.md` §7.4).
- **Alternatives considered**:
  - *Writing every tap reaction to Room*: Rejected because transient animations would cause redundant DB disk writes and risk race conditions under rapid tapping.

---

## 6. `Bag -> Use Cat Food` Target Selection

- **Decision**: In `UnifiedCafeDrawer` (`Bag` tab), tapping `Use` on `Cat Food` (when `owned_quantity >= 1`):
  - Checks owned cats with `healthPoint < 100`.
  - If at least one `SICK` or injured cat exists, switches/opens `CatHealthModal` so the user explicitly chooses which cat to cure/heal with `1` `Cat Food`.
  - If all owned cats are already at `100 HP`, disables/rejects usage with a concise non-destructive message (`"All cats are already at full HP!"`) without deducting `Cat Food`.
- **Rationale**:
  - Prevents accidentally spending `Cat Food` on an injured (`80 HP`) cat when the user meant to cure a locked `SICK` (`0 HP`) cat.
- **Alternatives considered**:
  - *Auto-curing the first sick cat silently*: Rejected because multiple cats can be `SICK` or injured simultaneously.

---

## 7. Non-Production Debug Economy Controls (`FR-020`)

- **Decision**: Enable `buildFeatures { buildConfig = true }` in `app/build.gradle.kts` and guard the debug economy panel (`+500 Fish Coins` button and `Force Next Gacha Roll` selector: `Auto`, `Force Mochi`, `Force Matcha`, `Force Yuzu`, `Force No Cat`) behind `if (BuildConfig.DEBUG)` inside `UnifiedCafeDrawer` (`Shop` tab footer). Store the forced-roll override in an in-memory `DebugGachaOverrideHolder` (or inside `GachaEngine` debug hook) injected via `AppContainer`, never mutating `EconomyConfig.kt`.
- **Rationale**:
  - `app/build.gradle.kts` currently lacks `buildConfig = true`, so enabling it is required for compile-time removal of debug helpers in release builds (`SC-006`).
  - Zero production economy constants in `EconomyConfig.kt` are touched.
- **Alternatives considered**:
  - *Runtime feature flag in DataStore*: Rejected because debug controls must be completely absent from release builds (`SC-006`).

---

## 8. Shared-Contract Seed Sync in `PurrmodoroDatabase.kt`

- **Decision**: Update the initial seed constants in `PurrmodoroDatabase.kt` (`DatabaseCallback.seedInitialData`) during Issue `#8` so `StoreItem` prices and `Wallet` starter balance match `EconomyConfig.kt` and `003-cafe-catdex-economy/spec.md`:
  - `Cat Food` (`CAT_FOOD`): **`30`** Fish Coins (unchanged)
  - `Normal Bait` (`NORMAL_BAIT`): `25` → **`75`** Fish Coins
  - `Premium Bait` (`PREMIUM_BAIT`): `50` → **`150`** Fish Coins
  - Starter `Wallet` (`wallet_id = 1`): `50` → **`150`** Fish Coins (preserving `001-core-architecture` FR-003 invariant `starter >= PREMIUM_BAIT.price`)
- **Rationale**:
  - Fresh installs and tests will align 100% with `EconomyConfig.kt` without changing table schemas, indexes, or SQLite triggers (database `version = 1` remains unchanged since app has not shipped to production).
- **Alternatives considered**:
  - *Hardcoding different prices in `EconomyConfig` than `PurrmodoroDatabase`*: Rejected because Shop UI reads prices from `StoreItem` while domain tests validate `EconomyConfig`.
