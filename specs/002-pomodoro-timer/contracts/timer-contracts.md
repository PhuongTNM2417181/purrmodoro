# Timer & Navigation Contracts (`002-pomodoro-timer`)

**Branch**: `spec/002-005-timer-stats` | **Plan**: [`../plan.md`](../plan.md) | **Spec**: [`../spec.md`](../spec.md)

---

## 1. Platform Driver Contract (`core/platform/BackgroundTimerDriver.kt`)

Platform-agnostic interface isolating Android `TimerForegroundService` (`specialUse`) from `feature/pomodoro/`:

```kotlin
interface BackgroundTimerDriver {
    fun start(endEpochMs: Long, sessionMode: String, taskTitle: String?)
    fun pause(remainingMs: Long, sessionMode: String, taskTitle: String?)
    fun resume(endEpochMs: Long, sessionMode: String, taskTitle: String?)
    fun stop()
}
```

- **Android Implementation**: `core/platform/android/TimerForegroundService.kt` + `AndroidBackgroundTimerDriver.kt`.
- **Notification Tap Contract**: Tapping the ongoing notification launches `MainActivity` and navigates directly to `PurrmodoroRoute.FocusSession` without overwriting an active `linkedTaskId`.

---

## 2. Pure-Kotlin State Machine Contract (`feature/pomodoro/domain/TimerStateMachine.kt`)

Must contain **zero** `android.*`, `java.time.*`, or `java.util.Date` imports; uses `ClockProvider` exclusively:

```kotlin
class TimerStateMachine(private val clockProvider: ClockProvider) {
    fun restore(persisted: TimerPersistedState): TimerSnapshot
    fun start(
        current: TimerSnapshot,
        mode: SessionMode,
        durationMinutes: Int,
        linkedTaskId: Long?,
        selectedCompanionCatId: Long?,
        consumedBaitItemId: Long?
    ): TimerSnapshot
    fun pause(current: TimerSnapshot): TimerSnapshot
    fun resume(current: TimerSnapshot): TimerSnapshot
    fun cancelOrGiveUp(current: TimerSnapshot): AbortOutcome // CancelWithRefund vs GiveUpWithPenalty
    fun complete(current: TimerSnapshot): TimerSnapshot
    fun remainingMs(current: TimerSnapshot): Long
    fun activeElapsedMs(current: TimerSnapshot): Long
    fun isInGracePeriod(current: TimerSnapshot): Boolean      // activeElapsedMs <= 15_000L
    fun isExpiredPendingClaim(current: TimerSnapshot): Boolean // RUNNING && now >= endEpochMs
}
```

---

## 3. ViewModel & UI State Contract (`feature/pomodoro/viewmodel/`)

`FocusSessionViewModel` exposes a single `StateFlow<FocusSessionUiState>` observed with `collectAsStateWithLifecycle()`:

- **`FocusSessionUiState`** fields:
  - `timerStatus: TimerStatus`, `sessionMode: SessionMode`, `plannedMinutes: Int`, `remainingMs: Long`
  - `isInGracePeriod: Boolean`, `isExpiredPendingClaim: Boolean` (`"Session Finished"` banner + `"Claim Rewards"` CTA)
  - `linkedTask: TaskSummary?` (`taskId`, `title`, `totalFocusedMinutes`) + `activeSessionNotice: String?` (task-switch guard notice)
  - `availableCats: List<CompanionCatOption>`, `selectedCompanionCatId: Long?`
  - `isSoloRecoveryMode: Boolean`, `showCureShortcut: Boolean` (`catFoodCount > 0 || walletBalance >= CAT_FOOD_PRICE`)
  - `selectedBait: BaitOption` (`NONE`, `NORMAL_BAIT`, `PREMIUM_BAIT`), `baitCounts: Map<BaitOption, Int>` (locked to `NONE` when `isSoloRecoveryMode == true`)
  - `completionModal: SessionCompleteState?` (Coins earned, `GachaOutcome`, `isSoloRecoveryMode`)
- **`FocusSessionEvent`** actions:
  - `OnEnterScreen(requestedTaskId: Long?)` (enforces active-session task-switch guard)
  - `OnSelectMode(mode: SessionMode)`, `OnUpdateDuration(minutes: Int)`
  - `OnSelectCompanion(ownedCatId: Long)`, `OnSelectBait(bait: BaitOption)`
  - `OnStart`, `OnPause`, `OnResume`, `OnCancel`, `OnConfirmGiveUp`, `OnSkipBreak`, `OnClaimExpiredRewards`, `OnDismissCompletionModal`, `OnDebugFastForward` (`BuildConfig.DEBUG` only)

---

## 4. `NavGraph.kt` Active-Timer Return Path Contract (`core/navigation/NavGraph.kt`)

`PurrmodoroNavShell` accepts live timer & wallet state wired from `AppContainer`:

```kotlin
data class ActiveTimerBannerState(
    val status: ActiveTimerStatus,
    val sessionMode: SessionMode,
    val formattedRemaining: String, // e.g., "24:12" or "00:00"
    val isExpiredPendingClaim: Boolean = false,
    val progressFraction: Float = 1f,
    val linkedTaskId: Long? = null,
    val linkedTaskTitle: String? = null
)
```

- **Cafe Tab (`PurrmodoroRoute.Cafe`)**: When `timerStatus != IDLE`, replaces `FOCUS NOW` with the live status pill (`FOCUSING · MM:SS`, `BREAK · MM:SS`, `PAUSED · MM:SS`, or `FINISHED · 00:00`). Tapping returns to `FocusSession`.
- **Tasks Tab (`PurrmodoroRoute.Tasks`)**: Does **not** render the bottom `MiniTimerBar` (to avoid overlapping the bottom-center `+` Add Task button). Instead, `core/ui/components/ActiveFocusTimerPills.kt` provides bright green (`colors.secondary`, or `colors.accentCoin` when `isExpiredPendingClaim`) pills: `FreeFocusTimerBanner` at the top of the task list for Free Focus / Break / filtered-out linked task, and `InlineTaskTimerPill` inside the linked task card replacing `FOCUS`. Tapping either returns to `FocusSession`.
- **Stats Tab (`PurrmodoroRoute.Stats`)**: When `timerStatus != IDLE`, displays the compact **Mini Timer Bar** above the Bottom Navigation Bar. Tapping returns to `FocusSession`.
- **Task-Switch Guard**: Tapping `Focus` on a task in `Tasks` when `timerStatus != IDLE` navigates to `FocusSession` while `FocusSessionViewModel` preserves the active session's original `linkedTaskId` and emits `activeSessionNotice`.

---

## 5. Cross-Feature Dependencies (Merged via Issue `#8`)

| Dependency | Owner | Used For |
| :--- | :--- | :--- |
| `EconomyConfig` | `#8` (`domain/model/`) | `FOCUS_MIN_MINUTES` (`25`), `FOCUS_MAX_MINUTES` (`300`), `BREAK_MIN_MINUTES` (`5`), `BREAK_MAX_MINUTES` (`60`), `GRACE_PERIOD_MS` (`15_000L`), `GIVE_UP_HP_PENALTY` (`20`), `CAT_FOOD_PRICE` (`30`), `SOLO_RECOVERY_COINS_PER_MIN` (`1`). |
| `CoinRewardCalculator` | `#8` (`domain/`) | Computes Fish Coins earned on `FOCUS` `COMPLETED` (`1 Fish Coin / min` in Solo Recovery). |
| `GachaEngine` | `#8` (`domain/`) | Rolls cat drop on `FOCUS` `COMPLETED` using bait tier (skipped / `0%` in Solo Recovery). |
| `CafeRepository` / `EconomyRepository` | `#8` (`domain/repository/`) | Read `OwnedCat` / `Wallet` / `InventoryItem`, atomic bait deduction/refund, `-20 HP` penalty + `SICK` slot update, coin payout, and new cat unlock. |
