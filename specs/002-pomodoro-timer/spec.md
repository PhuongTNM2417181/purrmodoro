# Feature Specification: Pomodoro Timer & Focus Session (`002-pomodoro-timer`)

**Feature Branch**: `spec/002-005-timer-stats`  
**Spec Issue**: `#5`  
**Code Issues**: `#9`, `#12`, `#13`, `#19` (P1)  
**Created**: 2026-12-16  
**Status**: Draft  
**Governing Constitution**: [`.specify/memory/constitution.md`](../../.specify/memory/constitution.md)  
**Core Architecture**: [`specs/001-core-architecture/spec.md`](../001-core-architecture/spec.md)  
**UI Guidelines**: [`specs/001-core-architecture/ui-guidelines.md`](../001-core-architecture/ui-guidelines.md)

---

## 1. Purpose & Scope

`002-pomodoro-timer` defines the **Focus & Break Timer** vertical slice for Purrmodoro:
1. **Timer State Machine (`IDLE` / `RUNNING` / `PAUSED`)**: Single active/paused session invariant, `FOCUS` (`25–300m`) and `BREAK` (`5–60m`) modes, and epoch-based remaining time calculation via `ClockProvider`.
2. **Background Execution & Process-Death Recovery**: `BackgroundTimerDriver` + Android `TimerForegroundService` (`specialUse`) with live countdown notification and `UserPrefsDataStore` persistence (`endEpochMs`, `timerStatus`, `sessionMode`, `pausedRemainingMs`, etc.).
3. **Companion Cat & Bait Mechanics**: Selecting a `HEALTHY` unlocked cat from `OwnedCat` (or activating **Solo Recovery Focus Mode** when all cats are `SICK`), consuming `NORMAL_BAIT` / `PREMIUM_BAIT` on Focus start, `15s` Grace Period (`CANCEL` with bait refund and `0` HP penalty), and post-Grace `Give Up` (`-20 HP`, `HP = 0 -> SICK`).
4. **Session Completion & Active Timer Return Path**: Persisting `FocusSession` to Room, updating `Task.total_focused_minutes`, invoking `CoinRewardCalculator` + `GachaEngine`, displaying the Session Complete + Gacha Modal, and wiring the live timer status pill (`Cafe`) and Mini Timer Bar (`Tasks` / `Stats`) in `NavGraph.kt`.
5. **P1 Polish (`#19`)**: Hold-to-Give-Up (`~1.2–1.5s` progress bar) after Grace Period and `BuildConfig.DEBUG`-only Fast-forward Timer helper.

---

## Clarifications

### Session 2026-12-17
- Q: How should the 15-second Grace Period be measured if the user pauses a Focus session within the first 15 seconds? → A: Active elapsed time (`plannedDurationMs - remainingMs <= 15_000L`); time spent `PAUSED` does not count against the 15s Grace Period.
- Q: If a `FOCUS` session's `endEpochMs` passes while the app is in the background or killed, what should happen when the user reopens the app? → A: Show a "Session Finished" banner and wait for the user to tap "Claim Rewards" before saving `FocusSession(COMPLETED)`, awarding Fish Coins, rolling Gacha, and showing `SessionCompleteModal`.
- Q: How should Focus work when all owned cats are `SICK` (`0 HP`)? → A: Activate **Solo Recovery Focus Mode** (no companion attached, reminder/shortcut to Bag or Shop if user has `Cat Food` or `>= 30` coins; user can still `START FOCUS` to earn `1 Fish Coin / min`, with Bait locked to `None` and Gacha disabled `0%` until at least 1 cat is cured to `HEALTHY`).
- Q: If a timer session is already `RUNNING` or `PAUSED` and the user taps `Focus` on a different task from the `Tasks` tab, what should happen? → A: Keep the active session unchanged (navigate to `FocusSession` with its original `linkedTaskId` and show a brief snackbar/notice that a session is already in progress).

---

## 2. User Scenarios & Testing *(mandatory)*

### User Story 1 - Background Countdown & Process-Death Recovery (Priority: P1, Issue `#9`)

A user starts a `FOCUS` or `BREAK` session, locks their phone or switches apps, and even if the OS kills the app process, the countdown continues accurately from `endEpochMs` and resumes seamlessly when reopened.

**Independent Test**: Run `TimerStateMachineTest` covering `IDLE -> RUNNING -> PAUSED -> RUNNING -> IDLE` transitions, single-session enforcement, and `ClockProvider` recovery after simulated process death. Verify `TimerForegroundService` notification updates on a real device/emulator.

**Acceptance Scenarios**:
1. **Given** the timer is `IDLE`, **When** the user starts a `FOCUS` (`25–300m`) or `BREAK` (`5–60m`) session, **Then** `TimerStateMachine` transitions to `RUNNING`, computes `endEpochMs = nowEpochMs + durationSec * 1000`, persists state to `UserPrefsDataStore`, and starts `TimerForegroundService`.
2. **Given** a session is `RUNNING`, **When** the user taps `PAUSE`, **Then** `pausedRemainingMs = (endEpochMs - nowEpochMs).coerceAtLeast(0L)` is persisted, `timerStatus` becomes `PAUSED`, and the foreground service notification reflects the paused state.
3. **Given** a session is `RUNNING` or `PAUSED`, **When** the app process is killed and relaunched, **Then** `UserPrefsDataStore` restores `timerStatus`, `sessionMode`, `endEpochMs`, `pausedRemainingMs`, `linkedTaskId`, `selectedCompanionCatId`, and `consumedBaitItemId`, and recomputes remaining seconds from `ClockProvider.nowEpochMs()`.
4. **Given** a session is already `RUNNING` or `PAUSED`, **When** an attempt is made to start another session, **Then** `TimerStateMachine` rejects the start so at most one session is active or paused at a time.

---

### User Story 2 - Focus Session Setup, Companion Picker & Grace Period (Priority: P1, Issue `#12`)

A user opens `FocusSession` (from `Cafe` or from a `Task` via `Focus`), optionally adjusts duration, selects a companion cat and optional bait, and controls the active timer (`PAUSE`/`RESUME`, free `CANCEL` within `15s`, or `Give Up` with `-20 HP` warning after `15s`).

**Independent Test**: Launch `FocusSession` from both `Cafe` and a `Task`; verify Active Task Banner, Focus/Break toggle, Tap-to-Edit Duration Picker (`25–300m` / `5–60m`), Bait chips, Companion Picker, `CANCEL` within `15s` (bait refunded, `0` HP lost), and `Give Up` dialog after `15s` (`-20 HP`).

**Acceptance Scenarios**:
1. **Given** the user navigates to `FocusSession(taskId)` from a `Task`, **When** the screen opens, **Then** the Active Task Banner slides down displaying the task's title and current `total_focused_minutes`.
2. **Given** the timer is `IDLE`, **When** the user taps the timer digits, **Then** a Tap-to-Edit Duration Picker allows selecting `25–300` minutes in `FOCUS` mode or `5–60` minutes in `BREAK` mode.
3. **Given** `FOCUS` mode is selected, **When** the user selects a `HEALTHY` companion cat and optional bait (`None` / `Normal Bait` / `Premium Bait`) — or enters **Solo Recovery Focus Mode** (`selectedCompanionCatId = null`, Bait locked to `None`) when all owned cats are `SICK` — and taps `START FOCUS`, **Then** `1` bait (if selected in normal mode) is atomically deducted from `InventoryItem`, and the timer enters `RUNNING`.
4. **Given** a `FOCUS` session has elapsed `<= 15s` (Grace Period), **When** the user taps `CANCEL`, **Then** the session is cancelled with `0` HP penalty, `1` bait is refunded if consumed at start, no `FocusSession` row is recorded, and `UserPrefsDataStore` is cleared to `IDLE`.
5. **Given** a `FOCUS` session has elapsed `> 15s`, **When** the user taps `Give Up` and confirms the warning dialog, **Then** `-20 HP` is deducted from `selectedCompanionCatId` (clamped at `0`; if `0`, `health_status` becomes `SICK` and the cat is locked/removed from Cafe per `001-core-architecture`), bait is NOT refunded, and a `FocusSession` row with `outcome_status = 'GIVEN_UP'`, `fish_coins_earned = 0`, `cat_id = NULL` is saved.
6. **Given** a `BREAK` session is `RUNNING` or `PAUSED`, **When** the user taps `SKIP`, **Then** `0` HP is deducted, `0` coins/cats are awarded, and `FocusSession` is recorded with `outcome_status = 'SKIPPED'`.

---

### User Story 3 - Session Completion, Gacha Modal & Active Timer Return Path (Priority: P1, Issue `#13`)

When a `FOCUS` session completes, the user receives Fish Coins and a Gacha roll result in a Session Complete + Gacha Modal, and while any session is active/paused, the user can navigate away and return via the `Cafe` status pill or `Tasks`/`Stats` Mini Timer Bar.

**Independent Test**: Complete a `FOCUS` session; verify `FocusSession` is inserted in Room, `Task.total_focused_minutes` is incremented (if linked), `CoinRewardCalculator` + `GachaEngine` results appear in the modal (New Cat `NEW!` / Duplicate / No Drop), and `NavGraph.kt` displays the live timer pill on `Cafe` and Mini Timer Bar on `Tasks`/`Stats`.

**Acceptance Scenarios**:
1. **Given** a `FOCUS` session reaches `00:00`, **When** completion runs, **Then** `CoinRewardCalculator` awards Fish Coins to `Wallet`, `GachaEngine` rolls using the consumed bait tier, `FocusSession` (`outcome_status = 'COMPLETED'`, `local_date` via `kotlinx-datetime`) is saved to Room, and if `linkedTaskId != null`, `Task.total_focused_minutes` is incremented by `plannedDurationMinutes`.
2. **Given** `GachaEngine` returns a result, **When** the Session Complete + Gacha Modal is shown, **Then** it handles all 3 outcomes: (a) **New Cat (`NEW!`)** — inserts `OwnedCat` (`HEALTHY`, `100 HP`) and shows sprite + rarity badge; (b) **Duplicate Cat** — shows duplicate message with `0` coin refund; (c) **No Drop** — shows Fish Coins earned only.
3. **Given** a timer is `RUNNING` or `PAUSED`, **When** the user navigates to `Cafe`, `Tasks`, or `Stats`, **Then** `Cafe` shows the live status pill (`FOCUSING · MM:SS` / `BREAK · MM:SS` / `PAUSED · MM:SS`) in place of `FOCUS NOW`, `Stats` shows the Mini Timer Bar above Bottom Nav, and `Tasks` shows a bright green (`Secondary`) `FreeFocusTimerBanner` at the top of the task list for Free Focus/Break (or filtered-out linked task) or replaces the linked task card's `FOCUS` button with a bright green (`Secondary`) `InlineTaskTimerPill` (no bottom bar on `Tasks` so it never collides with the `+` Add Task button); tapping any of them navigates back to `FocusSession`.

---

### User Story 4 - Hold-to-Give-Up Polish & Debug Timer Helper (Priority: P2 / P1-should, Issue `#19`)

After the `15s` Grace Period, `Give Up` requires holding the button for `~1.2–1.5s` with an `ErrorSick` progress indicator to prevent accidental abandonment, and `BuildConfig.DEBUG` builds include a Fast-forward Timer helper for rapid QA and demos.

**Independent Test**: Hold `Give Up` past `15s` and verify release-before-complete cancels the action while full hold triggers the confirmation/penalty. In `BuildConfig.DEBUG`, tap Fast-forward Timer to jump remaining time to `3s` and verify completion flow.

---

### Edge Cases & Clarified Rules

- **Companion Cat Selection & Solo Recovery Focus Mode (aligned with `#4`)**:
  - **At least 1 `HEALTHY` cat (`HP > 0`)**: User MUST select a `HEALTHY` cat from `OwnedCat` as their Focus companion (`SICK` cats are marked `SICK` and cannot be selected).
  - **All owned cats `SICK` (`0 HP`) — Solo Recovery Focus Mode**:
    - `selectedCompanionCatId` is `null` (no companion attached).
    - Display a cure reminder banner (with a shortcut to Cafe Bag/Shop whenever the user owns `Cat Food` or has `Wallet >= EconomyConfig.CAT_FOOD_PRICE`).
    - User can still `START FOCUS` normally to earn Fish Coins (`1 Fish Coin / min`, so `30m = 30` coins to buy `Cat Food`), but **Bait is locked to `None`** and **Gacha is disabled (`0%` roll)** to prevent exploiting sick cats.
    - Giving up in Solo Recovery Focus Mode incurs `0` HP penalty (no companion attached) and still records `FocusSession(GIVEN_UP)` with `0` coins.
    - As soon as at least 1 cat is cured back to `HEALTHY`, normal companion mode resumes.
- **Duration Bounds**: `FOCUS` is `25..300` minutes (default `25m`); `BREAK` is `5..60` minutes (default `5m` Short / `15m` Long).
- **Grace Period Boundary**: Measured by active elapsed time (`plannedDurationSec * 1000L - remainingMs <= 15_000L`; time spent `PAUSED` does not count). Active elapsed `<= 15_000L` ms (`15s`) triggers `CANCEL` (free, bait refunded); `> 15_000L` ms triggers `Give Up` (`-20 HP`, no bait refund).
- **Expired `endEpochMs` on Reopen**: If `timerStatus == RUNNING` and `clockProvider.nowEpochMs() >= endEpochMs` when the app reopens, display a `"Session Finished"` banner (`00:00`) and wait for the user to tap `"Claim Rewards"` before persisting `FocusSession(COMPLETED)`, awarding Fish Coins, rolling Gacha, clearing `UserPrefsDataStore`, and showing `SessionCompleteModal` (for `BREAK`, tapping dismisses to `IDLE` with `outcome_status = 'COMPLETED'`).
- **Active Session Task-Switch Guard**: If a session is already `RUNNING` or `PAUSED` and the user taps `Focus` on a different task from `Tasks`, navigate to `FocusSession` preserving the existing session's original `linkedTaskId` and display a brief notice that a session is already in progress.

---

## 3. Requirements *(mandatory)*

### 3.1 Functional Requirements

- **FR-001**: `TimerStateMachine` MUST be pure Kotlin (no `android.*`, `java.time.*`, or `java.util.Date`) and enforce `IDLE`, `RUNNING`, and `PAUSED` states with at most one active/paused session.
- **FR-002**: Remaining time MUST be computed from `endEpochMs - clockProvider.nowEpochMs()` (never by decrementing a UI counter).
- **FR-003**: `BackgroundTimerDriver` (`core/platform/`) MUST abstract foreground service start/pause/resume/stop, implemented on Android by `TimerForegroundService` (`foregroundServiceType="specialUse"` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`).
- **FR-004**: `UserPrefsDataStore` MUST persist `endEpochMs`, `timerStatus`, `sessionMode`, `pausedRemainingMs`, `plannedDurationSec`, `startedEpochMs`, `linkedTaskId`, `selectedCompanionCatId`, and `consumedBaitItemId`.
- **FR-005**: `FocusSessionViewModel` MUST expose a single `StateFlow<FocusSessionUiState>` observed via `collectAsStateWithLifecycle()`.
- **FR-006**: All colors, typography, and spacing MUST use `PurrmodoroTheme` and `core/ui/components/` per `ui-guidelines.md`.

### 3.2 Success Criteria

- **SC-001**: `TimerStateMachineTest` passes all state transition, single-session, Grace Period (`<= 15s` vs `> 15s`), and process-death recovery tests.
- **SC-002**: `.\gradlew.bat assembleDebug` and `.\gradlew.bat testDebugUnitTest` pass with zero errors.
- **SC-003**: Timer continues accurately across app backgrounding, screen rotation, and process kill on Android emulator/device.
