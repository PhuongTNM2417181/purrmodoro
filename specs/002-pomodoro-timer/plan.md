# Implementation Plan: Pomodoro Timer & Focus Session (`002-pomodoro-timer`)

**Branch**: `spec/002-005-timer-stats` | **Code Branch**: `feat/09-timer-focus-session` (`#9`, `#12`, `#13`), `feat/16-stats-and-qa` (`#19`)  
**Spec**: [`spec.md`](./spec.md)

---

## 1. Technical Context

- **Architecture**: Single-module MVVM + UDF (`StateFlow<FocusSessionUiState>`, `collectAsStateWithLifecycle()`), Manual DI via `AppContainer`.
- **KMP / iOS-Ready**: `TimerStateMachine`, `FocusSessionViewModel`, and `domain/` MUST NOT import `android.*`, `java.time.*`, or `java.util.Date`. Use `ClockProvider.nowEpochMs(): Long` and `kotlinx-datetime` for `local_date`.
- **Platform Boundary**: `BackgroundTimerDriver` interface in `core/platform/`; Android implementation `TimerForegroundService` (`specialUse`) in `core/platform/android/`.
- **Persistence**: `UserPrefsDataStore` for active/paused timer recovery; `PurrmodoroDatabase` (Room) for `FocusSession`, `Task`, `OwnedCat`, `CafeSlot`, `InventoryItem`, `Wallet`.
- **Cross-Feature Dependency**: Issue `#8` (`EconomyConfig`, `CoinRewardCalculator`, `GachaEngine`, `CafeRepository`, `EconomyRepository`) merges to `main` before `#12`–`#13` are wired.

---

## 2. Package & File Structure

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
│       │   └── TimerStateMachine.kt          # Pure Kotlin IDLE/RUNNING/PAUSED + Grace Period (#9)
│       ├── viewmodel/
│       │   ├── FocusSessionUiState.kt        # Immutable UI state + events (#12)
│       │   └── FocusSessionViewModel.kt      # Coordinates TimerStateMachine, Repos, Gacha (#12, #13)
│       └── ui/
│           ├── FocusSessionScreen.kt         # Main timer screen, Task banner, Bait, Companion (#12)
│           ├── DurationPickerDialog.kt       # Tap-to-Edit 25-300m / 5-60m picker (#12)
│           ├── CompanionPickerSheet.kt       # Unlocked cats + SICK soft-lock fallback (#12)
│           └── SessionCompleteModal.kt       # Coins + Gacha 3-case modal (#13)
└── app/src/test/java/com/purrmodoro/app/
    └── TimerStateMachineTest.kt              # Mandatory unit tests (#9)
```

---

## 3. Data & State Flow

1. **Start**: `FocusSessionViewModel` validates single-session rule -> if `FOCUS` and bait selected, atomically deducts `1` bait via `EconomyRepository` -> `TimerStateMachine.start(...)` computes `endEpochMs` -> persists to `UserPrefsDataStore` -> calls `BackgroundTimerDriver.start(...)`.
2. **Tick**: `FocusSessionViewModel` observes `ClockProvider` ticker while `RUNNING` and derives `remainingMs = (endEpochMs - clockProvider.nowEpochMs()).coerceAtLeast(0L)`.
3. **Pause / Resume**: Updates `pausedRemainingMs` / `endEpochMs` in `TimerStateMachine` + `UserPrefsDataStore` + `BackgroundTimerDriver`.
4. **Cancel (`<= 15s`) vs Give Up (`> 15s`)**:
   - `<= 15s`: `TimerStateMachine.cancel()` -> refund `1` bait if consumed, `0` HP penalty, clear `UserPrefsDataStore`, stop service.
   - `> 15s`: `TimerStateMachine.giveUp()` -> deduct `-20 HP` from companion cat (clamp `0`, `SICK` if `0`), save `FocusSession(GIVEN_UP)`, clear `UserPrefsDataStore`, stop service.
5. **Complete (`00:00`)**: Save `FocusSession(COMPLETED)` -> if `linkedTaskId != null`, add `plannedDurationMinutes` to `Task.total_focused_minutes` -> call `CoinRewardCalculator` + `GachaEngine` -> show `SessionCompleteModal`.
