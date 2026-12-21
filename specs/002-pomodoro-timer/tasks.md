# Tasks: Pomodoro Timer & Focus Session (`002-pomodoro-timer`)

**Input**: [`spec.md`](./spec.md), [`plan.md`](./plan.md)  
**Issue Mapping**: Each Phase maps 1:1 to a GitHub Code Issue so `/speckit.implement` can execute one Issue at a time.

---

## Phase 1: Background Timer Platform & State Machine (Issue `#9`)

**Goal**: Reliable background countdown, pure-Kotlin state machine, and process-death recovery.  
**Independent Test**: `.\gradlew.bat testDebugUnitTest` passes `TimerStateMachineTest`; foreground notification updates across backgrounding and pause/resume.

- [X] **T001** Create `app/src/main/java/com/purrmodoro/app/core/platform/BackgroundTimerDriver.kt` interface (`start`, `pause`, `resume`, `stop`).
- [X] **T002** Declare `TimerForegroundService` (`foregroundServiceType="specialUse"` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`) and `POST_NOTIFICATIONS` permission in `app/src/main/AndroidManifest.xml`.
- [X] **T003** Implement `app/src/main/java/com/purrmodoro/app/core/platform/android/TimerForegroundService.kt` with live countdown notification (`RUNNING` / `PAUSED`) and `AndroidBackgroundTimerDriver`.
- [X] **T004** Implement `app/src/main/java/com/purrmodoro/app/feature/pomodoro/domain/TimerStateMachine.kt` (pure Kotlin: `IDLE`/`RUNNING`/`PAUSED`, single-session invariant, `endEpochMs` via `ClockProvider`, active-elapsed `15s` Grace Period excluding `PAUSED` time, and expired-`endEpochMs` detection on reopen).
- [X] **T005** Wire `TimerStateMachine` persistence & process-death recovery with `UserPrefsDataStore` (including `"Session Finished"` pending-claim state when `nowEpochMs >= endEpochMs` on reopen), and register `BackgroundTimerDriver` and `TimerStateMachine` in `app/src/main/java/com/purrmodoro/app/core/di/AppContainer.kt`.
- [X] **T006** Write `app/src/test/java/com/purrmodoro/app/TimerStateMachineTest.kt` covering state transitions, single-session rule, active-elapsed Grace Period (`<= 15s` vs `> 15s` across pauses), and `ClockProvider` recovery (both in-progress and expired `endEpochMs`).

---

## Phase 2: FocusSession Screen & ViewModel (Issue `#12`)

**Goal**: Full Focus/Break setup, companion selection, Solo Recovery Focus Mode, Grace Period cancel, and Give Up flow.  
**Independent Test**: Launch `FocusSession` from `Cafe` and `Tasks`; verify Active Task Banner, task-switch guard, Duration Picker, Companion Picker + Solo Recovery Focus Mode, Bait chips, `15s` active-elapsed `CANCEL`, and post-Grace `Give Up` (`-20 HP` or `0` HP in Solo Recovery).

- [X] **T007** Create `app/src/main/java/com/purrmodoro/app/feature/pomodoro/viewmodel/FocusSessionUiState.kt` and `FocusSessionViewModel.kt` (single `StateFlow<FocusSessionUiState>`, no `android.*` imports, active-session task-switch guard preserving original `linkedTaskId` with notice, and `"Session Finished"` / `"Claim Rewards"` reopen state).
- [X] **T008** Build `app/src/main/java/com/purrmodoro/app/feature/pomodoro/ui/FocusSessionScreen.kt` with `PurrmodoroTheme` tokens: Active Task Banner (slides down when `taskId != null`), `FOCUS` / `BREAK` mode toggle, `PAUSE`/`RESUME` controls, Solo Recovery cure reminder banner (with Bag/Shop shortcut when affordable), and `"Session Finished"` (`00:00`) + `"Claim Rewards"` banner.
- [X] **T009** Build `app/src/main/java/com/purrmodoro/app/feature/pomodoro/ui/DurationPickerDialog.kt` (Tap-to-Edit: `25–300m` Focus, `5–60m` Break).
- [X] **T010** Build `app/src/main/java/com/purrmodoro/app/feature/pomodoro/ui/CompanionPickerSheet.kt` (require a `HEALTHY` unlocked cat when `>= 1` exists; activate **Solo Recovery Focus Mode** with `selectedCompanionCatId = null` when all owned cats are `SICK` at `0 HP`).
- [X] **T011** Wire 3 Bait chips (`None`, `Normal Bait`, `Premium Bait`) with atomic deduction on Focus start, locking Bait to `None` while in Solo Recovery Focus Mode.
- [X] **T012** Implement free `CANCEL` within `15s` active-elapsed Grace Period (refund `1` Bait, `0` HP, no `FocusSession` row) and `Give Up` warning Dialog (`-20 HP` on companion cat, or `0` HP in Solo Recovery, no Bait refund) after `15s`.

---

## Phase 3: Session Completion, Gacha Modal & NavGraph Timer (Issue `#13`)

**Goal**: Reward payout, Gacha modal, Room persistence, and cross-tab active-timer return path.  
**Independent Test**: Complete a `FOCUS` session (live `00:00` and via `"Claim Rewards"` banner); verify Room `FocusSession`, `Task.total_focused_minutes`, `SessionCompleteModal` (New Cat / Duplicate / No Drop / Solo Recovery `0%` Gacha), and `NavGraph.kt` pill + Mini Timer Bar.

- [X] **T013** Wire `CoinRewardCalculator` (`1 Fish Coin / min` in Solo Recovery) + `GachaEngine` (disabled / `0%` in Solo Recovery) on `FOCUS` completion (live `00:00` or `"Claim Rewards"` tap), save `FocusSession(COMPLETED)` to Room (`local_date` via `kotlinx-datetime`), and increment `Task.total_focused_minutes` if `linkedTaskId != null`.
- [X] **T014** Build `app/src/main/java/com/purrmodoro/app/feature/pomodoro/ui/SessionCompleteModal.kt` handling all 3 Gacha outcomes — New Cat (`NEW!`), Duplicate Cat (`0` coin refund), No Drop — plus Solo Recovery coin-only summary.
- [X] **T015** Wire live timer state & real `Wallet` balance into `app/src/main/java/com/purrmodoro/app/core/navigation/NavGraph.kt` (`FOCUSING · MM:SS` / `BREAK · MM:SS` / `PAUSED · MM:SS` pill on `Cafe` and Mini Timer Bar on `Tasks` / `Stats`, preserving active `linkedTaskId` on return).

---

## Phase 4 (P1-should): Hold-to-Give-Up Polish & Debug Helper (Issue `#19`)

**Goal**: Prevent accidental abandonment after Grace Period and enable fast QA/demo verification.  
**Independent Test**: Hold `Give Up` past `15s` (release early cancels, full hold triggers); test `Fast-forward Timer` in `BuildConfig.DEBUG`; complete full Light/Dark + rotation + process-kill QA.

- [X] **T016** Replace instant `Give Up` button (after `15s` active-elapsed Grace Period) with Hold-to-Give-Up (`~1.2–1.5s` press-and-hold with `ErrorSick` progress bar).
- [X] **T017** Add `BuildConfig.DEBUG`-only Fast-forward Timer helper for rapid QA/demo.
- [ ] **T018** Complete end-to-end manual QA in Light Mode & Dark Mode (`Espresso Night Mode`), screen rotation, process kill (`"Session Finished"` / `"Claim Rewards"` reopen flow), and Solo Recovery Focus Mode.

---

## Dependencies & Execution Order

- **Cross-Feature Prerequisite**: Merge Issue `#8` (`EconomyConfig`, `CoinRewardCalculator`, `GachaEngine`, `CafeRepository`, `EconomyRepository`) into `main` before wiring Phase 2 (`T010`–`T012`) and Phase 3 (`T013`–`T014`).
- **Phase Order**: Phase 1 (`#9`) → Phase 2 (`#12`) → Phase 3 (`#13`) → Phase 4 (`#19`, P1-should).
- **Verification Gate (before every commit/PR)**: `.\gradlew.bat assembleDebug` and `.\gradlew.bat testDebugUnitTest`.
