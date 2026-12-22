# Feature Specification: Core Architecture & Shared Contracts (`001-core-architecture`)

**Feature Branch**: `spec/001-core-architecture`  
**Created**: 2026-12-11  
**Status**: Draft  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](./ui-guidelines.md)

**Input**: Database specification (`Database information (1).pdf`, `Purrmodoro ERD.png`, `purrmodoro_schema.sql`, `Purrmodoro Database Schema & Constraints Specification`), Teammate Onboarding & 4-Sprint Roadmap (`onboarding.md`), and `ui-guidelines.md`.

---

## 1. Purpose & Scope

`001-core-architecture` defines the **shared foundation** for Purrmodoro so both vertical-slice developers (Dev A: Pomodoro & Stats; Dev B: Cafe/Catdex/Economy & Tasks) can build independently without merge conflicts or contract drift.

It specifies:
1. **Offline-First Local Persistence**: Room database (`PurrmodoroDatabase` / `purrmodoro.db` with 9 entities, relationships, constraints, and initial seed data) and Preferences DataStore (`UserPrefsDataStore` for timer recovery & user preferences).
2. **Shared Domain Contracts**: `EconomyConfig`, `CatCatalog` (3 fixed MVP species + `SpriteKey`), and `domain/repository/` interfaces.
3. **Navigation Shell**: 3-tab Cafe-first Bottom Navigation (`Tasks`, `Cafe` [Default Home], `Stats`) + `FocusSession` sub-route and active-timer return paths.
4. **Platform & DI Boundaries**: Manual DI via `AppContainer`, `ClockProvider`, and `BackgroundTimerDriver` (`TimerForegroundService` with `specialUse`) keeping `domain/` and ViewModels KMP/iOS-ready.
5. **UI & Theme Contract**: Delegated to [`ui-guidelines.md`](./ui-guidelines.md) (`PurrmodoroTheme`, `core/ui/components/`, `SpriteMapper.kt`).

---

## 2. User Scenarios & Testing *(mandatory)*

### User Story 1 - First Launch & Pre-Seeded Offline State (Priority: P1)

When a new user launches Purrmodoro for the first time without an internet connection or login, the app initializes its local database (`purrmodoro.db`), lands on the **Cafe** Home tab, and displays a starter `BASIC` cat in Cafe Slot 1 along with an initial Fish Coin balance sufficient to buy 1 Premium Bait.

**Why this priority**: Every feature (`Cafe`, `Shop`, `Pomodoro`, `Tasks`, `Stats`) depends on a valid, pre-seeded local database and working app shell on launch.

**Independent Test**: Freshly install and launch the app offline; verify Cafe Slot 1 is occupied by 1 `HEALTHY` (`100 HP`) `BASIC` cat, Slots 2 and 3 are `EMPTY`, Wallet balance equals at least the price of `PREMIUM_BAIT`, 3 species exist in `CatCatalog`, and 3 `StoreItem` / `InventoryItem` pairs exist with `owned_quantity = 0`.

**Acceptance Scenarios**:

1. **Given** a fresh app installation with no existing `purrmodoro.db`, **When** the app launches offline, **Then** `PurrmodoroDatabase` creates all 9 tables, seeds 3 `CatCatalog` entries (`1 BASIC`, `1 EPIC`, `1 LEGENDARY`), unlocks 1 starter `BASIC` cat in `OwnedCat` (`HEALTHY`, `100 HP`), places it in `CafeSlot` `1` (`IDLE`), leaves `CafeSlot` `2` and `3` as `EMPTY`, seeds 3 `StoreItem`s (`CAT_FOOD`, `NORMAL_BAIT`, `PREMIUM_BAIT`) with `InventoryItem.owned_quantity = 0`, and seeds `Wallet` (`wallet_id = 1`) with `fish_coin_balance >= StoreItem(PREMIUM_BAIT).price`.
2. **Given** the app has already been initialized, **When** the user closes and reopens the app, **Then** existing Wallet balance, OwnedCats, CafeSlots, Tasks, Tags, and FocusSessions persist without re-seeding or overwriting user progress.

---

### User Story 2 - 3-Tab Cafe-First Navigation & Active Timer Return Path (Priority: P1)

A user can switch freely between the 3 primary tabs (`Tasks` on the left, `Cafe` in the center as default Home, `Stats` on the right), open `FocusSession` from `Cafe` (`FOCUS NOW`) or `Tasks` (`Focus` on a task), and return to an active or paused session from any tab.

**Why this priority**: Establishes the shared `NavGraph` and prevents navigation/state conflicts between Dev A and Dev B screens.

**Independent Test**: Tap through `Tasks`, `Cafe`, and `Stats` tabs; launch `FocusSession` from both `Cafe` and a `Task`; navigate away while a timer is running/paused and verify the return pill/bar appears and navigates back to `FocusSession`.

**Acceptance Scenarios**:

1. **Given** the user opens the app, **When** the root `NavGraph` initializes, **Then** the `Cafe` tab is selected by default with the Top App Bar hidden so the Cafe background renders full-bleed.
2. **Given** the user is on `Tasks`, `Stats`, or `FocusSession`, **When** they view the screen, **Then** the `56.dp` Top App Bar (title + `CoinBadge`, plus `← Cafe` back button on `FocusSession`) and `64.dp` 3-tab Bottom Navigation Bar are visible.
3. **Given** a timer session is `RUNNING` or `PAUSED` and the user navigates to `Cafe`, `Tasks`, or `Stats`, **When** viewing those screens, **Then** `Cafe` displays the live status pill (`FOCUSING · MM:SS` / `BREAK · MM:SS` / `PAUSED · MM:SS`) in place of `FOCUS NOW`, and `Tasks`/`Stats` display a compact Mini Timer Bar above the Bottom Navigation Bar; tapping either returns to `FocusSession`.

---

### User Story 3 - Shared Data Integrity, Atomic Economy & Process-Death Recovery (Priority: P1)

All cross-feature data mutations (buying items, consuming bait, curing sick cats, deleting tasks with session history, claiming task completion bonuses, and persisting active timer state) maintain strict relational and transactional integrity even across app termination.

**Why this priority**: Shared database entities and DataStore keys are touched by both developers' features; invariants must be enforced in `data/local/` and `domain/` before feature slices are built.

**Independent Test**: Run unit/DAO tests verifying foreign key behaviors (`ON DELETE SET NULL` on `Task` deletion), unique constraints (1 copy per cat species, 1 slot per cat), sick-cat slot lock, daily 3-task bonus cap, and DataStore round-trip of active timer fields (`endEpochMs`, `timerStatus`, `sessionMode`, `pausedRemainingMs`).

**Acceptance Scenarios**:

1. **Given** a `Task` has linked `FocusSession` rows, **When** the `Task` is deleted, **Then** its `FocusSession` rows remain in history with `task_id = NULL` (`ON DELETE SET NULL`) and `task_title_snapshot` preserved so Stats, Streak, and the original task title in Recent Sessions are kept intact.
2. **Given** a `CafeSlot` contains an `OwnedCat` with `health_status = 'SICK'` (`health_point = 0`), **When** an operation attempts to swap or remove that cat from the slot, **Then** the operation is rejected until the cat is cured with `Cat Food`.
3. **Given** an active or paused timer session is running, **When** the app process is killed and restarted, **Then** `UserPrefsDataStore` restores `endEpochMs`, `timerStatus`, `sessionMode`, and `pausedRemainingMs`, and remaining time is recomputed from `ClockProvider.nowEpochMs()` without losing elapsed time.

---

### Edge Cases

- **Duplicate Gacha Roll**: Rolling a `cat_id` already present in `OwnedCat` MUST NOT insert a second row (enforced by `UNIQUE(cat_id)`) and MUST NOT refund Fish Coins.
- **Sick Cat Deadlock Prevention**: A `SICK` cat in a `CafeSlot` stays locked in that slot until cured; an unassigned `SICK` cat cannot be placed into an empty `CafeSlot` until cured. *(TBD / Open Question: companion selection and soft-lock recovery when all owned cats are `SICK` at `0 HP` and the Wallet cannot afford `Cat Food` will be finalized in `002-pomodoro-timer` and `003-cafe-catdex-economy`.)*
- **Break Session Isolation**: `BREAK` sessions MUST NOT consume `InventoryItem` bait (`item_id IS NULL`), MUST NOT roll a cat (`cat_id IS NULL`), and MUST award `0` Fish Coins.
- **Give Up / Skipped Session Rewards & Grace Period**: Cancelling a `FOCUS` session within the opening Grace Period (`<= 15s`, `CANCEL`) incurs `0` HP penalty, refunds `1` bait (`InventoryItem.owned_quantity += 1`) if bait was consumed at Focus start, records no `FocusSession` row, and clears active timer state in `UserPrefsDataStore`. Giving up after the Grace Period (`> 15s`) deducts `-20 HP` from the companion cat, does NOT refund bait, and records `outcome_status = 'GIVEN_UP'` with `fish_coins_earned = 0`, `cat_id IS NULL`, and `item_id` preserved. Other non-completed sessions (`SKIPPED`) also have `fish_coins_earned = 0` and `cat_id IS NULL`.
- **Non-Bait Item Consumption**: Only `NORMAL_BAIT` or `PREMIUM_BAIT` may be referenced by `FocusSession.item_id`; `CAT_FOOD` is strictly rejected.
- **Task Daily Bonus Cap & Overdue**: A task can claim its one-time `+20` Fish Coin completion bonus only if `status = 'COMPLETED'`, `total_focused_minutes >= 25`, it is not overdue (`deadline == null || completed_time <= deadline`), and fewer than `3` tasks have claimed the bonus on that `bonus_claimed_date` (`YYYY-MM-DD` local date).
- **Single Active/Paused Timer**: Starting a new session while another session is `RUNNING` or `PAUSED` MUST be prevented.
- **Midnight Local Date Rollover**: Local calendar dates (`local_date`, `bonus_claimed_date`) MUST be derived via `kotlinx-datetime` using the device's local timezone at the relevant event timestamp.

---

## 3. Requirements *(mandatory)*

### 3.1 Functional Requirements

#### Database & Persistence (`data/local/`)
- **FR-001**: System MUST persist all user data offline in a single Room database named `PurrmodoroDatabase` (`purrmodoro.db`) with foreign keys enabled (`PRAGMA foreign_keys = ON`).
- **FR-002**: System MUST define the 9 Room entities (`Tag`, `Task`, `CatCatalog`, `OwnedCat`, `CafeSlot`, `Wallet`, `StoreItem`, `InventoryItem`, `FocusSession`) matching the schema, constraints, indexes, and referential actions in Section 3.2.
- **FR-003**: System MUST seed initial data atomically on database creation (`RoomDatabase.Callback.onCreate`): 3 `CatCatalog` species (`1 BASIC`, `1 EPIC`, `1 LEGENDARY`), 1 starter `BASIC` `OwnedCat` (`HEALTHY`, `100 HP`) placed in `CafeSlot` `1` (`IDLE`), `CafeSlot` `2` and `3` as `EMPTY`, 3 `StoreItem`s (`CAT_FOOD`, `NORMAL_BAIT`, `PREMIUM_BAIT`) with matching `InventoryItem`s (`owned_quantity = 0`), and `Wallet` (`wallet_id = 1`) with starter Fish Coins `>= StoreItem(PREMIUM_BAIT).price`.
- **FR-004**: System MUST persist active/paused timer state (`endEpochMs`, `timerStatus`, `sessionMode`, `pausedRemainingMs`, `plannedDurationSec`, `startedEpochMs`, `linkedTaskId`, `selectedCompanionCatId`, `consumedBaitItemId`) and user timer duration defaults in Preferences DataStore (`UserPrefsDataStore`).
- **FR-005**: Repositories MUST be the sole layer accessing Room DAOs and DataStore; ViewModels MUST NOT access DAOs directly.

#### Shared Domain & Configuration (`domain/`)
- **FR-006**: All economy, gacha, timer, and penalty constants (starter coins, item prices, coin earn rates, gacha drop probabilities, rarity weights, task bonus `+20`, task min focus `25` min, daily bonus cap `3`, HP penalty `20`, Grace Period `15s`, Focus `25–300m`, Break `5–60m`) MUST be centralized in `domain/model/EconomyConfig.kt`.
- **FR-007**: The 3 fixed MVP cat species metadata (`catId`, `name`, `rarity`, `spriteKey`, `frameCount`, `fps`, `anchorOffset`) MUST be defined in `domain/model/CatCatalog.kt` using a `SpriteKey` enum without referencing `R.drawable.*`, `cats.json`, or `AssetManager`.
- **FR-008**: `domain/` and all `ViewModel` classes MUST NOT import `android.*`, `java.time.*`, or `java.util.Date`; timestamps MUST use Unix epoch milliseconds (`Long`) and calendar/local-date logic MUST use `kotlinx-datetime`.

#### Navigation & UI Shell (`core/navigation/`, `core/theme/`, `core/ui/`)
- **FR-009**: `core/navigation/NavGraph.kt` MUST provide a 3-tab Bottom Navigation shell (`Tasks`, `Cafe` [default Home], `Stats`) plus the `FocusSession` sub-route under Home (accepting optional `taskId: Long?`), and expose active-timer state for the Cafe status pill and Tasks/Stats Mini Timer Bar.
- **FR-010**: All screens MUST consume `PurrmodoroTheme` tokens (Light Warm Cream & Dark Espresso Night Mode), `PurrmodoroTypography`, `PurrmodoroShapes`, and `core/ui/components/` as specified in [`ui-guidelines.md`](./ui-guidelines.md).
- **FR-011**: All pixel-art sprites MUST live flat in `app/src/main/res/drawable-nodpi/`, map exclusively from `SpriteKey` in `core/ui/SpriteMapper.kt`, and render with `FilterQuality.None`.

#### Platform & Dependency Injection (`core/platform/`, `core/di/`)
- **FR-012**: Manual DI MUST be wired in `core/di/AppContainer.kt` instantiated by `PurrmodoroApp` (no Hilt or Dagger; KSP is used exclusively for Room).
- **FR-013**: Active timer countdowns MUST run behind a platform-agnostic `BackgroundTimerDriver` interface in `core/platform/` implemented on Android by `TimerForegroundService` (`foregroundServiceType="specialUse"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` declared in `AndroidManifest.xml`) under `core/platform/android/`.
- **FR-014**: Remaining timer duration MUST be computed from `endEpochMs` via `ClockProvider.nowEpochMs()`, never by decrementing a UI counter, and at most one timer session may be `RUNNING` or `PAUSED` at a time.

---

### 3.2 Key Entities & Database Schema (`purrmodoro.db`)

All 9 entities, cardinalities, foreign keys, and invariants are derived from `Purrmodoro ERD.png`, `Database information (1).pdf`, and `purrmodoro_schema.sql`:

| Entity | Primary Key | Key Attributes & Types | Relationships & Invariants |
| :--- | :--- | :--- | :--- |
| **`Tag`** | `tag_id` (`Long`, auto) | `tag_name` (`String`, unique, non-blank), `custom_color` (`String`, `#RRGGBB` or `#AARRGGBB`) | `1:N` optional with `Task`. |
| **`Task`** | `task_id` (`Long`, auto) | `tag_id` (`Long?`), `title` (`String`, non-blank), `priority` (`LOW \| MEDIUM \| HIGH`), `deadline` (`Long?` epoch ms), `status` (`ACTIVE \| COMPLETED`), `total_focused_minutes` (`Int >= 0`), `completion_bonus_claimed_status` (`Boolean`), `bonus_claimed_date` (`String?` `YYYY-MM-DD`), `created_time` (`Long`), `completed_time` (`Long?`) | `tag_id` → `Tag(tag_id)` `ON DELETE SET NULL ON UPDATE CASCADE`. `COMPLETED` requires `completed_time >= created_time`. Bonus requires `COMPLETED`, `total_focused_minutes >= 25`, not overdue, and max `3` claimed per `bonus_claimed_date`. |
| **`CatCatalog`** | `cat_id` (`Int`, `1..3`) | `name` (`String`, unique), `rarity` (`BASIC \| EPIC \| LEGENDARY`) | Fixed 3 MVP species (`1 BASIC`, `1 EPIC`, `1 LEGENDARY`); extensible post-MVP without schema changes. |
| **`OwnedCat`** | `owned_cat_id` (`Long`, auto) | `cat_id` (`Int`, unique), `health_status` (`HEALTHY \| SICK`), `health_point` (`Int`, `0..100`), `unlocked_time` (`Long`) | `cat_id` → `CatCatalog(cat_id)` `ON DELETE RESTRICT ON UPDATE CASCADE`. `UNIQUE(cat_id)` enforces max 1 copy per species. `SICK` ↔ `health_point == 0`; `HEALTHY` ↔ `health_point > 0`. |
| **`CafeSlot`** | `slot_number` (`Int`, `1..3`) | `owned_cat_id` (`Long?`, unique), `status` (`EMPTY \| IDLE \| SLEEP \| SICK`) | `owned_cat_id` → `OwnedCat(owned_cat_id)` `ON DELETE SET NULL ON UPDATE CASCADE`. `UNIQUE(owned_cat_id)` prevents placing 1 cat in multiple slots. `SICK` cat is locked in its slot until cured. Tap-to-pet reactions (`WASH_SIT`, `WASH_LIE`, `SCRATCH`, `MEOW_SIT`, `MEOW_LIE`, `YAWN`, `HISS`) are transient UI state and not persisted in Room. |
| **`Wallet`** | `wallet_id` (`Int = 1`) | `fish_coin_balance` (`Int >= 0`) | Singleton row (`wallet_id = 1`); balance cannot go negative. |
| **`StoreItem`** | `store_item_id` (`Int`) | `name` (`String`, unique), `type` (`CAT_FOOD \| NORMAL_BAIT \| PREMIUM_BAIT`, unique), `price` (`Int > 0`), `description` (`String`) | Fixed 3 shop items. |
| **`InventoryItem`** | `item_id` (`Long`, auto) | `store_item_id` (`Int`, unique), `owned_quantity` (`Int >= 0`) | `1:1` with `StoreItem` (`ON DELETE RESTRICT ON UPDATE CASCADE`). |
| **`FocusSession`** | `session_id` (`Long`, auto) | `task_id` (`Long?`), `item_id` (`Long?`), `cat_id` (`Int?`), `mode` (`FOCUS \| BREAK`), `outcome_status` (`COMPLETED \| GIVEN_UP \| SKIPPED`), `planned_duration` (`Int > 0` sec), `actual_duration` (`Int` `0..planned_duration` sec), `start_time` (`Long`), `end_time` (`Long >= start_time`), `local_date` (`String` `YYYY-MM-DD`), `fish_coins_earned` (`Int >= 0`), `task_title_snapshot` (`String?`) | `task_id` → `Task` (`ON DELETE SET NULL`, preserving `task_title_snapshot` for History); `item_id` → `InventoryItem` (`ON DELETE SET NULL`, bait types only); `cat_id` → `CatCatalog` (`ON DELETE RESTRICT`). `FOCUS` → `COMPLETED \| GIVEN_UP`; `BREAK` → `COMPLETED \| SKIPPED` with no bait, no cat, `0` coins. |

---

## 4. Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: `.\gradlew.bat assembleDebug` and `.\gradlew.bat testDebugUnitTest` succeed with zero errors after scaffolding `core/`, `data/local/`, `domain/`, and `PurrmodoroApp`.
- **SC-002**: Fresh app launch offline creates `purrmodoro.db` with all 9 tables, foreign keys enabled, 1 starter `BASIC` cat in `CafeSlot` `1`, and initial `Wallet` balance `>= PREMIUM_BAIT` price in under 1 second.
- **SC-003**: 100% of `domain/` and `ViewModel` files contain zero imports of `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*`.
- **SC-004**: Active timer state (`endEpochMs`, `timerStatus`, `sessionMode`, `pausedRemainingMs`) survives process death and recomputes remaining seconds accurately via `ClockProvider`.
- **SC-005**: All shared database invariants (task deletion preserving session history, single copy per cat species, sick cat slot lock, daily 3-task bonus cap, and non-negative balances/quantities) pass automated DAO/unit verification.

---

## 5. Assumptions & Dependencies

- **Offline-Only MVP**: No remote sync, user accounts, or network APIs are included in `001-core-architecture`.
- **Feature Slice Ownership**:
  - `specs/001-core-architecture/`, `core/`, `data/local/`, and `domain/repository/` are shared contracts reviewed by both developers before modification.
  - Feature-specific user flows, exact gacha probability tables, and screen-level behavior are specified in `002-pomodoro-timer`, `003-cafe-catdex-economy`, `004-task-management`, and `005-statistics`.
- **Design Tokens & Components**: All visual tokens, Light/Dark palettes, typography, spacing, and shared Composable APIs are governed by [`specs/001-core-architecture/ui-guidelines.md`](./ui-guidelines.md).
- **MVP Test & Live Demo Strategy**: Production economy and gacha odds remain untouched in `EconomyConfig.kt`. Verification and live demos rely on Compose `@Preview` states for UI variants, injectable `Random` / `nextDouble` in `GachaEngineTest` for deterministic branch coverage, and `BuildConfig.DEBUG`-only demo helpers (Force Next Gacha Roll, Fast-forward Timer, `+500` Fish Coins) for rapid end-to-end presentations.
