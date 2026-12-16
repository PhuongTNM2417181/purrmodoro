# Tasks: Cat Cafe, Catdex & Gacha Economy (`003-cafe-catdex-economy`)

**Input**: Design documents from `specs/003-cafe-catdex-economy/`  
**Prerequisites**: [`plan.md`](./plan.md), [`spec.md`](./spec.md), [`research.md`](./research.md), [`data-model.md`](./data-model.md), [`contracts/economy-cafe-contracts.md`](./contracts/economy-cafe-contracts.md), [`quickstart.md`](./quickstart.md)  
**Issue Alignment**: Phase 1 = `#8` (`EconomyConfig`, Gacha, Repo, Tests) · Phase 2 = `#10` (`Cafe` Home & HUD) · Phase 3 = `#11` (`Unified Cafe Drawer` & `Cat Health Modal`) · Phase 4 (P1) = `#18` (`Debug Economy Controls` & Polish)

**Tests**: Mandatory unit tests (`CoinRewardCalculatorTest`, `GachaEngineTest`, `CompanionEligibilityPolicyTest`) are explicitly required by `.specify/memory/constitution.md` and `specs/003-cafe-catdex-economy/spec.md` (`SC-001`, `SC-004`).

**Organization**: Tasks follow the 4 issue-aligned phases while mapping each story deliverable to `[US1]`–`[US5]` from `spec.md` so each phase is independently testable and verifiable.

## Format: `[ID] [P?] [Story?] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Maps to User Story in `spec.md` (`[US1]`–`[US5]`); omitted on shared foundation and final cross-cutting polish tasks
- All file paths are relative to the repository root (`e:/Project/AndroidProject/purrmodoro/`)

---

## Phase 1: Issue `#8` — `EconomyConfig`, Gacha Engine, Repositories & Mandatory Unit Tests (`US1`, `US4`, Foundational) 🎯 MVP Foundation

**Goal**: Deliver the pure-Kotlin economy constants, coin reward calculator, Streak-boosted Gacha engine, Solo Recovery eligibility policy, atomic Room-backed repositories (`EconomyRepository` & `CafeRepository`), synced DB seed values (`150` starter coins, `30`/`75`/`150` items), `AppContainer` DI wiring, and mandatory JVM unit tests.

**Independent Test**: Run `.\gradlew.bat testDebugUnitTest` and verify `CoinRewardCalculatorTest`, `GachaEngineTest`, and `CompanionEligibilityPolicyTest` pass all boundary, duplicate-roll, 4-day Streak (`+0%`..`+15%`, Day 5 reset), `10,000`-trial statistical (`±1.5%`), and Solo Recovery soft-lock scenarios with zero `android.*`, `java.time.*`, or `R.drawable.*` imports in `domain/`.

### Shared Domain Models & Seed Sync (Foundational)

- [ ] T001 [P] Create centralized MVP economy, price (`30`/`75`/`150`), starter balance (`150`), HP (`100`/`-20`), Grace Period (`15s`), Gacha base drop (`20%`/`45%`/`70%`), and 4-day Streak cycle (`+5%`/step) constants in `app/src/main/java/com/purrmodoro/app/domain/model/EconomyConfig.kt`
- [ ] T002 [P] Create pure-Kotlin domain models and constrained enums (`CatHealthStatus`, `CafeSlotStatus`, `StoreItemType`, `BaitTier`, `GachaOutcomeType`, `SessionMode`, `SessionOutcomeStatus`, `OwnedCat`, `CafeSlot`, `CafeSlotAnchor`, `StoreItemWithInventory`, `GachaRollResult`, `CompanionEligibility`, `FocusSettlementResult`) enforcing field constraints (`OwnedCat.healthPoint`, `OwnedCat.healthStatus`, `OwnedCat.catId`, `OwnedCat.unlockedTimeEpochMs`, `CafeSlot.slotNumber`, `CafeSlot.ownedCat`, `CafeSlot.status`, `CafeSlot.anchorX`, `CafeSlot.anchorY`, `CafeSlotAnchor.slotNumber`, `CafeSlotAnchor.anchorX`, `CafeSlotAnchor.anchorY`, `StoreItemWithInventory.price`, `StoreItemWithInventory.ownedQuantity`, `StoreItemWithInventory.type`, `GachaRollResult.outcome`, `GachaRollResult.rolledSpecies`, `GachaRollResult.effectiveDropChance`, `GachaRollResult.streakBonusApplied`, `CompanionEligibility.isSoloRecoveryMode`, `CompanionEligibility.canCureImmediately`, `CompanionEligibility.allowedBaitTiers`, `CompanionEligibility.selectableHealthyCats`, `CompanionEligibility.sickCats`, `FocusSettlementResult.coinsEarned`, `FocusSettlementResult.gachaResult`, `FocusSettlementResult.baitRefunded`) per `data-model.md` in `app/src/main/java/com/purrmodoro/app/domain/model/EconomyCafeModels.kt`
- [ ] T003 [P] Sync initial seed constants (`Wallet.fish_coin_balance = 150`, `StoreItem` prices `CAT_FOOD = 30`, `NORMAL_BAIT = 75`, `PREMIUM_BAIT = 150` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/data/local/PurrmodoroDatabase.kt` *(shared contract — flag in PR for cross-review)*
- [ ] T004 [P] Create `DebugGachaOverrideHolder` (`ForcedGachaOverride`, `setOverride`, `consumeOverride`, `peekOverride`) for non-production Gacha overrides in `app/src/main/java/com/purrmodoro/app/domain/economy/DebugGachaOverrideHolder.kt`

### Pure-Kotlin Domain Engines & Eligibility Policy

- [ ] T005 [P] [US1] Implement `CoinRewardCalculator` (`1` coin/completed Focus min for `COMPLETED` `FOCUS`; `0` for `CANCEL`, `GIVEN_UP`, `BREAK`; `FocusSettlementResult.coinsEarned` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/domain/economy/CoinRewardCalculator.kt`
- [ ] T006 [P] [US1] Implement `GachaEngine` with injectable `Random`, 4-day Streak bonus (`streakStep = (streakDays - 1) % 4`, `+5%`/step, Day 5 reset), `20%/45%/70%` base drops, conditional rarity rolls, `NEW`/`DUPLICATE`/`NONE` classification, and `Solo Recovery` bypass (`GachaRollResult.outcome`, `GachaRollResult.rolledSpecies`, `GachaRollResult.effectiveDropChance`, `GachaRollResult.streakBonusApplied` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/domain/economy/GachaEngine.kt`
- [ ] T007 [P] [US4] Implement `CompanionEligibilityPolicy` enforcing `HEALTHY` companion selection when available and automatic Solo Recovery Mode (`CompanionEligibility.isSoloRecoveryMode`, `CompanionEligibility.canCureImmediately`, `CompanionEligibility.allowedBaitTiers`, `CompanionEligibility.selectableHealthyCats`, `CompanionEligibility.sickCats` per `data-model.md`) when all owned cats are `SICK` (`0 HP`) in `app/src/main/java/com/purrmodoro/app/domain/economy/CompanionEligibilityPolicy.kt`

### Shared Repositories & Manual DI Wiring

- [ ] T008 [P] [US1] Define `EconomyRepository` and `EconomyMutationResult` interface (`observeWalletBalance`, `observeStoreInventory`, `getWalletBalance`, `buyItem`, `reserveBait`, `refundBait`, `creditFocusCoins`, `debugGrantCoins`) in `app/src/main/java/com/purrmodoro/app/domain/repository/EconomyRepository.kt`
- [ ] T009 [P] [US1] Define `CafeRepository` and `CafeMutationResult` interface (`observeCafeSlots`, `observeOwnedCats`, `getOwnedCats`, `randomizeHealthySlotPoses`, `placeOrSwapCat`, `removeCatFromSlot`, `cureOrHealCat`, `applyGiveUpPenalty`, `unlockCatIfAbsent`) in `app/src/main/java/com/purrmodoro/app/domain/repository/CafeRepository.kt`
- [ ] T010 [US1] Implement transactional `RoomEconomyRepository` using `database.withTransaction` for atomic `Wallet.fish_coin_balance` and `StoreItemWithInventory.ownedQuantity` updates (non-negative guards, bait-only reservation/refund via `FocusSettlementResult.baitRefunded` per `data-model.md`) in `app/src/main/java/com/purrmodoro/app/data/repository/RoomEconomyRepository.kt` (depends on T001, T002, T003, T008)
- [ ] T011 [US1] Implement transactional `RoomCafeRepository` using `database.withTransaction` for atomic `CafeSlot` placement/swap/removal, `50% IDLE / 50% SLEEP` healthy pose refresh (`CafeSlot.status`, `CafeSlot.slotNumber`, `CafeSlot.ownedCat`), `SICK` slot-lock enforcement, `Cat Food` cure/heal (`OwnedCat.healthPoint`, `OwnedCat.healthStatus`), `-20 HP` Give Up penalty, and `unlockCatIfAbsent` (`OwnedCat.catId`, `OwnedCat.unlockedTimeEpochMs`) per `data-model.md` in `app/src/main/java/com/purrmodoro/app/data/repository/RoomCafeRepository.kt` (depends on T001, T002, T003, T009)
- [ ] T012 [US1] Wire `economyRepository`, `cafeRepository`, `coinRewardCalculator`, `gachaEngine`, `companionEligibilityPolicy`, and `debugGachaOverrideHolder` lazily into `app/src/main/java/com/purrmodoro/app/core/di/AppContainer.kt` (depends on T004, T005, T006, T007, T010, T011)

### Mandatory Unit Tests (`JUnit4` + `kotlinx-coroutines-test`)

- [ ] T013 [P] [US1] Write `CoinRewardCalculatorTest` covering `25m`/`30m`/`50m`/`120m`/`300m` `COMPLETED` `FOCUS`, sub-minute truncation, `CANCEL`, `GIVEN_UP`, and `BREAK` `0`-coin rules in `app/src/test/java/com/purrmodoro/app/CoinRewardCalculatorTest.kt` (depends on T005)
- [ ] T014 [P] [US1] Write `GachaEngineTest` covering deterministic boundary rolls, 4-day Streak cycle (`Day 1..4` `+0%..+15%`, `Day 5` reset `+0%`), `NEW` vs `DUPLICATE` (`0`-refund) vs `NONE`, Solo Recovery `0%` lock, and `10,000`-trial statistical tolerances (`±1.5%`) for `NONE` (`20%`→`35%`), `NORMAL_BAIT` (`45%`→`60%`), and `PREMIUM_BAIT` (`70%`→`85%`) in `app/src/test/java/com/purrmodoro/app/GachaEngineTest.kt` (depends on T006)
- [ ] T015 [P] [US4] Write `CompanionEligibilityPolicyTest` verifying `HEALTHY`-required selection when `>= 1` healthy cat exists, Solo Recovery activation when all owned cats are `SICK` (`0 HP`) with `Wallet < 30` & `0` `Cat Food`, `canCureImmediately` flag when `Cat Food >= 1` or `Wallet >= 30`, and `NONE`-only bait lock in `app/src/test/java/com/purrmodoro/app/CompanionEligibilityPolicyTest.kt` (depends on T007)

**Checkpoint (`#8`)**: Run `.\gradlew.bat testDebugUnitTest` — all unit tests pass and `domain/` contains zero forbidden imports (`android.*`, `java.time.*`, `java.util.Date`, `R.drawable.*`).

---

## Phase 2: Issue `#10` — Cafe Home Screen, Horizontal Panning, 3 Anchored Slots, Floating HUD & Organic Petting (`US2`)

**Goal**: Replace the Cafe placeholder with the interactive full-bleed horizontally pannable `CafeScreen`, 3 normalized image-anchored `CafeSlot`s (`50% IDLE / 50% SLEEP` for healthy cats, no `"Tap to pet!"` prompt, organic petting reactions, `SICK` blue-violet rendering + `FERAL` prompt), fixed floating HUD (`Streak`, `CoinBadge`, `HP` pill, `MENU` with `ErrorSick` dot, `FOCUS NOW` CTA), and wire it into `NavGraph.kt`.

**Independent Test**: Launch offline on a fresh install: verify Slot 1 shows `Mochi` (`100 HP`, `IDLE`) with **no** `"Tap to pet!"` prompt, Slots 2–3 show `+ Place cat`, `CoinBadge` shows `150`; drag horizontally across `cafe_bg.png` confirming edge clamping, synchronized slot movement, and fixed HUD/Bottom Nav; tap healthy vs sick cats confirming reactions; verify HUD shortcuts open `Stats`, `Shop`, `Cat Health Modal`, `Catdex`, and `Focus Session`.

- [ ] T016 [P] [US2] Create `CafeUiState` (`CafeDrawerTab`, `PetReactionState`, slot/cat/inventory lists, `sickCatCount`, `healthyCatCount`, modal/drawer flags, `pendingTargetSlotNumber`, `activePetReactions`, `forcedGachaLabel`) in `app/src/main/java/com/purrmodoro/app/feature/cafe/viewmodel/CafeUiState.kt` (depends on T002)
- [ ] T017 [P] [US2] Create `CafeUiEvent` sealed interface covering `OnEnterCafe`, `OnTapCatInSlot`, `OnTapEmptySlot`, `OnOpenMenuDrawer`, `OnOpenShopDrawer`, `OnOpenHealthModal`, `OnPlaceOrSwapCat`, `OnRemoveCatFromSlot`, `OnCureOrHealCat`, `OnBuyStoreItem`, `OnUseCatFoodFromBag`, and debug actions in `app/src/main/java/com/purrmodoro/app/feature/cafe/viewmodel/CafeUiEvent.kt` (depends on T002, T004)
- [ ] T018 [US2] Implement pure-Kotlin `CafeViewModel` (observing `CafeRepository`, `EconomyRepository`, and `FocusSessionDao` streak; refreshing `50% IDLE / 50% SLEEP` poses on `OnEnterCafe`; managing per-slot transient `PetReactionState` `~1.2s` coroutine jobs safely across rapid taps; zero `Context`/`Activity` imports) in `app/src/main/java/com/purrmodoro/app/feature/cafe/viewmodel/CafeViewModel.kt` (depends on T012, T016, T017)
- [ ] T019 [US2] Implement full-bleed horizontally pannable `CafeScreen` (`horizontalScroll` clamped to `cafe_bg.png` edges, initial center on Slot 1, `FilterQuality.None`, `BoxWithConstraints` normalized `CafeSlotAnchor` (`CafeSlotAnchor.anchorX`, `CafeSlotAnchor.anchorY` per `data-model.md`) positioning for Slots `1..3`, no `"Tap to pet!"` prompt, `CatSprite` + `CatHpBar` + `EMPTY` `+ Place cat` slots, `SICK` tint + thermometer + `FERAL` reaction, organic healthy petting + floating hearts + haptics) in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/CafeScreen.kt` (depends on T018)
- [ ] T020 [US2] Add fixed floating HUD (`statusBarsPadding()` + `displayCutoutPadding()` top-left `Streak` pill, `CoinBadge`, `HP` pill; top-right `MENU` button with `ErrorSick` dot when `sickCatCount > 0`; bottom-center `FOCUS NOW` / active timer return pill) in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/CafeScreen.kt` (depends on T019)
- [ ] T021 [US2] Wire `CafeViewModel` (via `AppContainer`), live `Wallet.fish_coin_balance` for `CoinBadge`, `Stats`/`FocusSession` navigation callbacks, and `CafeScreen` into `app/src/main/java/com/purrmodoro/app/core/navigation/NavGraph.kt` and `app/src/main/java/com/purrmodoro/app/MainActivity.kt` (depends on T018, T020)

**Checkpoint (`#10`)**: Run `.\gradlew.bat assembleDebug`; visually verify Cafe Home panning, normalized slots, organic petting, and fixed HUD in both Warm Cream Light Mode and Espresso Night Dark Mode.

---

## Phase 3: Issue `#11` — Unified Cafe Drawer (`Catdex` / `Shop` / `Bag`) & `Cat Health Modal` (`US2`, `US3`)

**Goal**: Deliver the `~85%` Unified Cafe Drawer (`Catdex`, `Shop`, `Bag`), `Cat Health Modal`, two-way `CafeSlot` placement/swap/remove, atomic Shop purchases (`30`/`75`/`150`), Bag `Cat Food` target flow, and strict `SICK` (`0 HP`) slot-lock / curing enforcement.

**Independent Test**: Open `MENU` (`Catdex`) and `CoinBadge` (`Shop`), buy `Cat Food` (`30`) and Baits (`75`/`150`) verifying `0`-negative balance guards, place/swap/remove healthy cats from both `+ Place cat` and `Catdex`, lock a slotted cat at `0 HP` (`SICK`) confirming `"Cure before swapping"`, block placing an unassigned `SICK` cat, and cure via `Cat Health Modal` / `Catdex` / `Bag` restoring `100 HP` and unlocking the slot.

- [ ] T022 [P] [US2] Implement `UnifiedCafeDrawer` (`~85%` height `ModalBottomSheet` with segmented `Catdex` / `Shop` / `Bag` tabs and `navigationBarsPadding()`) shell and `Catdex` 3-column grid (unlocked `CatSprite`, `RarityBadge`, `CatHpBar`, status `Slot X` / `SICK` / `Available`, locked `???` silhouettes, two-way `Place in Cafe` / `Swap` / `Remove` using `CafeSlot.slotNumber` and `CafeSlot.status` per `data-model.md`, disabled swap/remove `"Cure before swapping"` on slotted `SICK` cats, `Cure (1 Food)` button) in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/UnifiedCafeDrawer.kt` (depends on T018)
- [ ] T023 [US3] Implement `Shop` sub-tab inside `UnifiedCafeDrawer` displaying live `CoinBadge` balance and all 3 `StoreItemWithInventory` cards (`Cat Food` `30`, `Normal Bait` `75`, `Premium Bait` `150` via `StoreItemWithInventory.price`, `StoreItemWithInventory.ownedQuantity`, `StoreItemWithInventory.type` per `data-model.md`) with atomic `Buy` action disabled when balance `< price` in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/UnifiedCafeDrawer.kt` (depends on T022)
- [ ] T024 [US3] Implement `Bag` sub-tab inside `UnifiedCafeDrawer` displaying owned `StoreItemWithInventory.ownedQuantity` counts and `Use` action on `Cat Food` (routing to `CatHealthModal` when any owned cat has `OwnedCat.healthPoint < 100` or showing `"All cats are already at full HP!"` without deducting when all cats are `100 HP`) in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/UnifiedCafeDrawer.kt` (depends on T022)
- [ ] T025 [P] [US3] Implement `CatHealthModal` (opened from Cafe `HP` pill, `Bag -> Use`, or `SICK` cat tap prompt) listing all 3 `CafeSlot`s and unassigned `SICK` cats (`OwnedCat.healthPoint`, `OwnedCat.healthStatus` per `data-model.md`) with `CatHpBar`, `"Cure before swapping"` lock cue, and one-tap `Cure (1 Food)` / `Heal (1 Food)` or `Buy Cat Food (30c)` Shop shortcut in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/CatHealthModal.kt` (depends on T018)
- [ ] T026 [US3] Connect `UnifiedCafeDrawer`, `CatHealthModal`, `SICK` tap cure-prompt dialog, and feedback snackbar/banners inside `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/CafeScreen.kt` (depends on T020, T023, T024, T025)
- [ ] T027 [US3] Verify all `CafeViewModel` mutation handlers (`OnPlaceOrSwapCat`, `OnRemoveCatFromSlot`, `OnCureOrHealCat`, `OnBuyStoreItem`, `OnUseCatFoodFromBag`, `OnTapEmptySlot`) surface clear user-facing rejection/success feedback messages in `app/src/main/java/com/purrmodoro/app/feature/cafe/viewmodel/CafeViewModel.kt` (depends on T018, T026)

**Checkpoint (`#11`)**: Full Cafe, Catdex, Shop, Bag, and Cat Health Modal flows work offline with atomic balances, enforced `SICK` slot lock, and instant cure recovery.

---

## Phase 4 (P1 / Week 4 Polish): Issue `#18` — Debug Economy Controls, `NavGraph` Cleanup & Full Validation (`US5`)

**Goal**: Add `BuildConfig.DEBUG`-only demo economy helpers (`+500 Fish Coins`, `Force Next Gacha Roll`) without touching `EconomyConfig.kt`, clean up `NavGraph.kt` / `AGENTS.md` Repo Map references, and pass full automated & manual QA validation. *(Note: `SessionCompleteModal` Gacha reveal UI belongs strictly to `002-pomodoro-timer` per `spec.md` Clarifications.)*

**Independent Test**: Trigger `+500 Fish Coins` and `Force Next Gacha Roll` in a debug build and verify overrides apply without modifying `EconomyConfig.kt`; confirm release build strips `BuildConfig.DEBUG` demo controls completely; run `.\gradlew.bat assembleDebug testDebugUnitTest` and `quickstart.md` checks.

- [ ] T028 [US5] Enable `buildFeatures { buildConfig = true }` in `app/build.gradle.kts` so debug-only demo UI compiles out in release builds *(shared build file — flag in PR for cross-review)*
- [ ] T029 [US5] Add `BuildConfig.DEBUG`-gated demo economy section (`+500 Fish Coins` button and `Force Next Gacha Roll` selector: `Auto`, `Force Mochi`, `Force Matcha`, `Force Yuzu`, `Force No Cat` wired to `DebugGachaOverrideHolder` via `CafeViewModel`) to the `Shop` footer in `app/src/main/java/com/purrmodoro/app/feature/cafe/ui/UnifiedCafeDrawer.kt` (depends on T023, T028)
- [ ] T030 Clean up placeholder subtitle strings for Cafe in `app/src/main/java/com/purrmodoro/app/core/navigation/NavGraph.kt` and update `AGENTS.md` Section 1.1 Repo Map (removing `[planned]` tags for implemented `EconomyConfig.kt`, `domain/repository/`, `feature/cafe/`, `GachaEngineTest`, `CoinRewardCalculatorTest`) in `AGENTS.md` (depends on T021, T029)
- [ ] T031 Run full validation checklist from `specs/003-cafe-catdex-economy/quickstart.md` (`.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`, KMP static import scan on `domain/` and `feature/cafe/viewmodel/`, and Light/Dark emulator QA) (depends on T015, T027, T030)

---

## Dependencies & Execution Order

### Phase & Issue Dependencies

- **Phase 1 (`#8` — `EconomyConfig`, Gacha, Repos, Tests)**: No upstream feature dependencies (uses existing `001-core-architecture` Room DB & `CatCatalog`). **BLOCKS Phases 2, 3, 4** and unblocks Dev A's `002-pomodoro-timer` settlement integration (`#12`, `#13`).
- **Phase 2 (`#10` — `Cafe` Home & HUD)**: Depends on Phase 1 (`#8`) completion (`CafeRepository`, `EconomyRepository`, `AppContainer`).
- **Phase 3 (`#11` — `Unified Cafe Drawer` & `Cat Health Modal`)**: Depends on Phase 1 (`#8`) and integrates with `CafeScreen` / `CafeViewModel` from Phase 2 (`#10`).
- **Phase 4 (`#18` — Debug Economy Controls & Polish)**: Depends on Phases 1–3 (`#8`, `#10`, `#11`).

### Within-Phase Parallel Opportunities

- **Phase 1 (`#8`)**: `T001`–`T007` can all run in parallel (distinct files in `domain/model/`, `domain/economy/`, `PurrmodoroDatabase.kt`), and `T008`–`T009` can run in parallel; `T013` (`CoinRewardCalculatorTest`), `T014` (`GachaEngineTest`), and `T015` (`CompanionEligibilityPolicyTest`) can run in parallel once their engines (`T005`–`T007`) exist.
- **Phase 2 (`#10`)**: `T016` (`CafeUiState.kt`) and `T017` (`CafeUiEvent.kt`) can run in parallel before `T018` (`CafeViewModel.kt`).
- **Phase 3 (`#11`)**: `T022` (`UnifiedCafeDrawer.kt`) and `T025` (`CatHealthModal.kt`) can be built in parallel once `T018` (`CafeViewModel.kt`) is complete.

---

## Parallel Example: Phase 1 (`#8`)

```text
# Parallel batch 1 (domain models, constants, seed sync, debug holder):
T001: EconomyConfig.kt
T002: EconomyCafeModels.kt
T003: PurrmodoroDatabase.kt (seed sync)
T004: DebugGachaOverrideHolder.kt

# Parallel batch 2 (pure-Kotlin engines & repository interfaces):
T005: CoinRewardCalculator.kt
T006: GachaEngine.kt
T007: CompanionEligibilityPolicy.kt
T008: EconomyRepository.kt
T009: CafeRepository.kt

# Parallel batch 3 (mandatory JVM unit tests after engines):
T013: CoinRewardCalculatorTest.kt
T014: GachaEngineTest.kt
T015: CompanionEligibilityPolicyTest.kt
```

---

## Implementation Strategy

### MVP Delivery Sequence (Matches Issue Graph `#8 -> #10 -> #11 -> #18`)

1. **Milestone 1 — Issue `#8` (Phase 1)**: Ship pure-Kotlin `EconomyConfig`, `GachaEngine`, `CoinRewardCalculator`, `CompanionEligibilityPolicy`, Room repositories, synced seed values, and passing JVM unit tests first so Dev A (`002-pomodoro-timer`) is immediately unblocked.
2. **Milestone 2 — Issue `#10` (Phase 2)**: Ship interactive horizontally pannable `CafeScreen`, 3 normalized `CafeSlot`s (`50/50` `IDLE`/`SLEEP`, organic petting, `SICK` visuals), and fixed floating HUD wired in `NavGraph.kt`.
3. **Milestone 3 — Issue `#11` (Phase 3)**: Ship `UnifiedCafeDrawer` (`Catdex`, `Shop`, `Bag`) and `CatHealthModal` completing the full offline Cat Cafe economy & slot-lock/curing loop.
4. **Milestone 4 — Issue `#18` (Phase 4)**: Ship `BuildConfig.DEBUG` demo controls (`+500 Fish Coins`, `Force Next Gacha Roll`), clean up `NavGraph.kt` / `AGENTS.md`, and complete full `quickstart.md` verification.
