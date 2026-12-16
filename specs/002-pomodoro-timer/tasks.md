# Tasks: Pomodoro Timer & Focus Session (`002-pomodoro-timer`)

**Input**: [`spec.md`](./spec.md), [`plan.md`](./plan.md)  
**Issue Mapping**: Each Phase maps 1:1 to a GitHub Code Issue so `/speckit.implement` can execute one Issue at a time.

---

## Phase 1: Background Timer Platform & State Machine (Issue `#9`)

- [ ] **T001** Create `core/platform/BackgroundTimerDriver.kt` interface (`start`, `pause`, `resume`, `stop`).
- [ ] **T002** Declare `TimerForegroundService` (`foregroundServiceType="specialUse"` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`) and `POST_NOTIFICATIONS` permission in `app/src/main/AndroidManifest.xml`.
- [ ] **T003** Implement `core/platform/android/TimerForegroundService.kt` with live countdown notification (`RUNNING` / `PAUSED`) and `AndroidBackgroundTimerDriver`.
- [ ] **T004** Implement `feature/pomodoro/domain/TimerStateMachine.kt` (pure Kotlin: `IDLE`/`RUNNING`/`PAUSED`, single-session invariant, `endEpochMs` via `ClockProvider`, `15s` Grace Period check).
- [ ] **T005** Wire `TimerStateMachine` persistence & process-death recovery with `UserPrefsDataStore`.
- [ ] **T006** Write `app/src/test/java/com/purrmodoro/app/TimerStateMachineTest.kt` covering state transitions, single-session rule, Grace Period (`<= 15s` vs `> 15s`), and `ClockProvider` recovery.

---

## Phase 2: FocusSession Screen & ViewModel (Issue `#12`)

- [ ] **T007** Create `feature/pomodoro/viewmodel/FocusSessionUiState.kt` and `FocusSessionViewModel.kt` (single `StateFlow<FocusSessionUiState>`, no `android.*` imports).
- [ ] **T008** Build `FocusSessionScreen.kt` with `PurrmodoroTheme` tokens: Active Task Banner (slides down when `taskId != null`), `FOCUS` / `BREAK` mode toggle, and `PAUSE`/`RESUME` controls.
- [ ] **T009** Build `DurationPickerDialog.kt` (Tap-to-Edit: `25–300m` Focus, `5–60m` Break).
- [ ] **T010** Build `CompanionPickerSheet.kt` (all unlocked cats from `OwnedCat`, `SICK` badge + soft-lock fallback when all cats are `SICK` and `wallet < CAT_FOOD_PRICE`).
- [ ] **T011** Wire 3 Bait chips (`None`, `Normal Bait`, `Premium Bait`) with atomic deduction on Focus start.
- [ ] **T012** Implement free `CANCEL` within `15s` Grace Period (refund `1` Bait, `0` HP) and `Give Up` warning Dialog (`-20 HP`) after `15s`.

---

## Phase 3: Session Completion, Gacha Modal & NavGraph Timer (Issue `#13`)

- [ ] **T013** Wire `CoinRewardCalculator` + `GachaEngine` on `FOCUS` completion, save `FocusSession` to Room, and increment `Task.total_focused_minutes` if `linkedTaskId != null`.
- [ ] **T014** Build `SessionCompleteModal.kt` handling all 3 Gacha outcomes: New Cat (`NEW!`), Duplicate Cat (`0` coin refund), and No Drop.
- [ ] **T015** Wire live timer state & real `Wallet` balance into `core/navigation/NavGraph.kt` (`FOCUSING · MM:SS` / `BREAK · MM:SS` / `PAUSED · MM:SS` pill on `Cafe` and Mini Timer Bar on `Tasks` / `Stats`).

---

## Phase 4 (P1-should): Hold-to-Give-Up Polish & Debug Helper (Issue `#19`)

- [ ] **T016** Replace instant `Give Up` button (after `15s` Grace Period) with Hold-to-Give-Up (`~1.2–1.5s` press-and-hold with `ErrorSick` progress bar).
- [ ] **T017** Add `BuildConfig.DEBUG`-only Fast-forward Timer helper for rapid QA/demo.
- [ ] **T018** Complete end-to-end manual QA in Light Mode & Dark Mode (`Espresso Night Mode`), screen rotation, and process kill.
