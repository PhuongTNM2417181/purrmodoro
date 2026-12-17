# Research & Architectural Decisions (`002-pomodoro-timer`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`plan.md`](./plan.md) | **Spec**: [`spec.md`](./spec.md)

---

## D1 — Android Foreground Service Type (`specialUse`)

- **Decision**: Run active countdown notifications via `TimerForegroundService` declared with `android:foregroundServiceType="specialUse"` and `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` in `app/src/main/AndroidManifest.xml`, placed in `core/platform/android/TimerForegroundService.kt` behind `core/platform/BackgroundTimerDriver.kt`.
- **Rationale**: Targeting `compileSdk = 37` / `targetSdk = 37` requires every foreground service to declare a valid FGS type. `specialUse` is explicitly specified in `.specify/memory/constitution.md` for user-initiated Pomodoro focus timers and avoids `SCHEDULE_EXACT_ALARM` permission prompts. Placing `BackgroundTimerDriver` in `core/platform/` keeps `feature/pomodoro/` and ViewModels KMP/iOS-ready.
- **Alternatives considered**:
  - `WorkManager`: Cannot update a live second-by-second countdown notification while backgrounded.
  - `AlarmManager` exact alarms: Adds `SCHEDULE_EXACT_ALARM` permission friction on Android 14+ and still requires a notification channel when active.

---

## D2 — Epoch-Based Countdown & Active-Elapsed Grace Period

- **Decision**: Compute remaining time dynamically as `remainingMs = (endEpochMs - clockProvider.nowEpochMs()).coerceAtLeast(0L)` while `RUNNING`. Measure the `15s` Grace Period by **active elapsed time** (`plannedDurationSec * 1000L - remainingMs <= 15_000L`), excluding time spent in `PAUSED`.
- **Rationale**: Storing `endEpochMs` in `UserPrefsDataStore` ensures zero timer drift across Doze mode, configuration changes, and OS process death. Measuring active elapsed time guarantees a user who pauses immediately after starting (`e.g.`, at `5s`) is not unfairly penalized with `-20 HP` while paused.
- **Alternatives considered**:
  - Decrementing a UI `MutableStateFlow<Int>` ticker every second: Drifts when throttled in background and resets on process death.
  - Wall-clock Grace Period (`nowEpochMs - startedEpochMs <= 15_000L`): Penalizes users who pause within the first 15 seconds.

---

## D3 — Expired `endEpochMs` Reopen Flow (`"Session Finished"` Banner)

- **Decision**: When the app reopens (or resumes from background) and finds `timerStatus == "RUNNING"` with `clockProvider.nowEpochMs() >= endEpochMs`, transition UI into a pending-claim `"Session Finished"` (`00:00`) banner state and wait for the user to tap `"Claim Rewards"` before inserting `FocusSession(COMPLETED)`, incrementing `Task.total_focused_minutes`, awarding Fish Coins, rolling Gacha, clearing `UserPrefsDataStore`, and showing `SessionCompleteModal` (for `BREAK`, tapping dismisses to `IDLE` with `outcome_status = 'COMPLETED'`).
- **Rationale**: Clarified in `spec.md` (Session 2026-12-17). Prevents jarring unsolicited modals on cold launch and lets the user intentionally trigger and view their Gacha roll animation/result.
- **Alternatives considered**:
  - Immediate auto-completion & modal popup on `Application` / `ViewModel` init: Could interrupt navigation or surprise the user before they return to `FocusSession`.

---

## D4 — Solo Recovery Focus Mode (Anti-Soft-Lock aligned with `#4`)

- **Decision**:
  - When `>= 1` owned cat is `HEALTHY` (`health_point > 0`), the user MUST pick a `HEALTHY` companion cat (`SICK` cats cannot be selected).
  - When **all** owned cats are `SICK` (`0 HP`), activate **Solo Recovery Focus Mode**: `selectedCompanionCatId = null`, display a cure reminder banner (with a direct shortcut to Cafe Bag/Shop if the user owns `Cat Food` or has `Wallet >= EconomyConfig.CAT_FOOD_PRICE`), lock Bait to `None`, disable Gacha (`0%`), still award `1 Fish Coin / min` (`30m = 30` coins), and apply `0` HP penalty if Give Up occurs. Normal companion mode resumes as soon as at least 1 cat is cured to `HEALTHY`.
- **Rationale**: Eliminates the `0 HP` + `< 30` coins soft-lock while preventing players from intentionally neglecting sick cats to farm Bait-boosted Gacha without HP risk.
- **Alternatives considered**:
  - Blocking `START FOCUS` until a cat is cured: Causes an unrecoverable soft-lock when `Wallet < 30` and `Cat Food == 0`.
  - Allowing `SICK` cats in normal Focus with Gacha enabled: Removes the penalty/incentive loop for curing cats.

---

## D5 — Single-Session Invariant & Active-Session Task-Switch Guard

- **Decision**: `TimerStateMachine` enforces at most one `RUNNING` or `PAUSED` session at a time. If a session is already active/paused and the user taps `Focus` on a different task in `Tasks`, `NavGraph` / `FocusSessionViewModel` opens `FocusSession` keeping the existing session's original `linkedTaskId` intact and displays a brief snackbar/notice that a session is already in progress.
- **Rationale**: Guarantees `Task.total_focused_minutes`, `consumedBaitItemId`, and `selectedCompanionCatId` remain consistent for the active session and prevents accidental task-switching mid-Focus.
- **Alternatives considered**:
  - Rebinding `linkedTaskId` mid-session: Risks splitting credit or confusing which task earned the session minutes.
