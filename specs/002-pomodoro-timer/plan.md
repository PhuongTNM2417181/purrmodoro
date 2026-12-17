# Implementation Plan: Pomodoro Timer & Focus Session (`002-pomodoro-timer`)

**Branch**: `spec/002-005-timer-stats` | **Code Branch**: `feat/09-timer-focus-session` (`#9`, `#12`, `#13`), `feat/16-stats-and-qa` (`#19`)  
**Spec**: [`spec.md`](./spec.md)  
**Design Artifacts**: [`research.md`](./research.md) · [`data-model.md`](./data-model.md) · [`contracts/timer-contracts.md`](./contracts/timer-contracts.md) · [`quickstart.md`](./quickstart.md)

---

## 1. Technical Context

- **Architecture**: Single-module MVVM + UDF (`StateFlow<FocusSessionUiState>`, `collectAsStateWithLifecycle()`), Manual DI via `AppContainer`.
- **KMP / iOS-Ready**: `TimerStateMachine`, `FocusSessionViewModel`, and `domain/` MUST NOT import `android.*`, `java.time.*`, or `java.util.Date`. Use `ClockProvider.nowEpochMs(): Long` and `kotlinx-datetime` for `local_date`.
- **Platform Boundary**: `BackgroundTimerDriver` interface in `core/platform/`; Android implementation `TimerForegroundService` (`specialUse` + `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`) in `core/platform/android/`.
- **Persistence**: `UserPrefsDataStore` for active/paused timer recovery; `PurrmodoroDatabase` (Room) for `FocusSession`, `Task`, `OwnedCat`, `CafeSlot`, `InventoryItem`, `Wallet`.
- **Cross-Feature Dependency**: Issue `#8` (`EconomyConfig`, `CoinRewardCalculator`, `GachaEngine`, `CafeRepository`, `EconomyRepository`) merges to `main` before `#12`–`#13` are wired.

---

## 2. Constitution Check

- [x] **Offline-First**: Room + `UserPrefsDataStore` only; zero network/backend calls.
- [x] **Single-Module MVVM + UDF & Manual DI**: `FocusSessionViewModel` exposes one `StateFlow<FocusSessionUiState>` wired via `AppContainer`; no Hilt/Dagger, no `Context`/`Activity` in ViewModel.
- [x] **Background Timer**: `TimerForegroundService` (`specialUse`) behind `BackgroundTimerDriver`; remaining time derived from `endEpochMs` via `ClockProvider`; at most one `RUNNING` or `PAUSED` session.
- [x] **KMP / iOS-Ready**: Zero `android.*`, `java.time.*`, `java.util.Date`, or `R.drawable.*` imports in `domain/` and ViewModels.
- [x] **UI & Assets**: `PurrmodoroTheme` tokens + `core/ui/components/` only; `FilterQuality.None` for pixel sprites.
- [x] **Mandatory Tests**: `TimerStateMachineTest` covering state transitions, single-session invariant, active-elapsed `15s` Grace Period, and `ClockProvider` recovery.

---

## 3. Package & File Structure

```text
app/src/main/java/com/purrmodoro/app/
├── core/
│   ├── platform/
│   │   ├── BackgroundTimerDriver.kt          # Platform-agnostic driver interface (#9)
│   │   └── android/
│   │       └── TimerForegroundService.kt     # specialUse FGS + countdown notification (#9)
│   └── navigation/
│       └── NavGraph.kt                       # Wire live timer pill & Mini Timer Bar (#13)
├── feature/
│   └── pomodoro/
│       ├── domain/
│       │   └── TimerStateMachine.kt          # Pure Kotlin IDLE/RUNNING/PAUSED + active-elapsed 15s Grace (#9)
│       ├── viewmodel/
│       │   ├── FocusSessionUiState.kt        # Immutable UI state (incl. Solo Recovery & Session Finished banner) (#12)
│       │   └── FocusSessionViewModel.kt      # Coordinates TimerStateMachine, Repos, Gacha, task-switch guard (#12, #13)
│       └── ui/
│           ├── FocusSessionScreen.kt         # Main timer screen, Task banner, Solo Recovery banner, Bait, Companion (#12)
│           ├── DurationPickerDialog.kt       # Tap-to-Edit 25-300m / 5-60m picker (#12)
│           ├── CompanionPickerSheet.kt       # HEALTHY unlocked cats + SICK badge / Solo Recovery Mode (#12)
│           └── SessionCompleteModal.kt       # Coins + Gacha 3-case modal (0% Gacha in Solo Recovery) (#13)
└── app/src/test/java/com/purrmodoro/app/
    └── TimerStateMachineTest.kt              # Mandatory unit tests (#9)
```

---

## 4. Data & State Flow

1. **Navigation & Active-Session Guard**: Opening `FocusSession(taskId)` while `timerStatus` is `RUNNING` or `PAUSED` preserves the existing session's `linkedTaskId` and emits a brief snackbar/notice instead of overwriting it.
2. **Solo Recovery Focus Mode Check (aligned with `#4`)**:
   - If `OwnedCat` has `>= 1` `HEALTHY` (`HP > 0`) cat: require a `HEALTHY` companion; `SICK` cats are non-selectable.
   - If **all** `OwnedCat` rows are `SICK` (`0 HP`): enter **Solo Recovery Focus Mode** (`selectedCompanionCatId = null`, show cure reminder banner + shortcut to Cafe Bag/Shop if `Cat Food` owned or `Wallet >= EconomyConfig.CAT_FOOD_PRICE`, lock Bait to `None`, disable Gacha `0%`).
3. **Start**: `FocusSessionViewModel` validates single-session rule -> if `FOCUS` and not Solo Recovery and bait selected, atomically deducts `1` bait via `EconomyRepository` -> `TimerStateMachine.start(...)` computes `endEpochMs` -> persists to `UserPrefsDataStore` -> calls `BackgroundTimerDriver.start(...)`.
4. **Tick & Reopen Recovery**:
   - While `RUNNING`, `FocusSessionViewModel` derives `remainingMs = (endEpochMs - clockProvider.nowEpochMs()).coerceAtLeast(0L)`.
   - On app reopen with `timerStatus == RUNNING` and `nowEpochMs >= endEpochMs`, expose a `"Session Finished"` (`00:00`) banner and wait for the user to tap `"Claim Rewards"` before running completion (for `BREAK`, tapping dismisses to `IDLE` with `COMPLETED`).
5. **Pause / Resume**: Updates `pausedRemainingMs` / `endEpochMs` in `TimerStateMachine` + `UserPrefsDataStore` + `BackgroundTimerDriver`.
6. **Cancel (`<= 15s`) vs Give Up (`> 15s`)**:
   - Active elapsed time = `plannedDurationSec * 1000L - remainingMs` (time spent `PAUSED` does not count).
   - `<= 15_000L` ms: `TimerStateMachine.cancel()` -> refund `1` bait if consumed, `0` HP penalty, no `FocusSession` row, clear `UserPrefsDataStore`, stop service.
   - `> 15_000L` ms: `TimerStateMachine.giveUp()` -> if `selectedCompanionCatId != null`, deduct `-20 HP` (clamp `0`, `SICK` if `0`); in Solo Recovery (`selectedCompanionCatId == null`), `0` HP penalty -> save `FocusSession(GIVEN_UP)`, clear `UserPrefsDataStore`, stop service.
7. **Complete (`00:00` / `"Claim Rewards"` tap)**: Save `FocusSession(COMPLETED)` (`local_date` via `kotlinx-datetime`) -> if `linkedTaskId != null`, add `plannedDurationMinutes` to `Task.total_focused_minutes` -> call `CoinRewardCalculator` (`1 Fish Coin / min` in Solo Recovery) -> call `GachaEngine` (skipped / `0%` in Solo Recovery) -> clear `UserPrefsDataStore`, stop service -> show `SessionCompleteModal`.
