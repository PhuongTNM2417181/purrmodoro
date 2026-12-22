package com.purrmodoro.app.feature.pomodoro.domain

import com.purrmodoro.app.core.platform.BackgroundTimerDriver
import com.purrmodoro.app.data.local.datastore.TimerPersistedState
import com.purrmodoro.app.data.local.datastore.TimerPreferences
import com.purrmodoro.app.domain.model.SessionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Pure-Kotlin persistence abstraction over timer recovery state and duration preferences.
 */
interface TimerStateStore {
    val timerState: Flow<TimerPersistedState>
    val timerPreferences: Flow<TimerPreferences>
    suspend fun saveTimerState(state: TimerPersistedState)
    suspend fun clearTimerState()
    suspend fun setDefaultFocusMinutes(minutes: Int)
    suspend fun setDefaultBreakMinutes(minutes: Int)
}

data class TimerRecoveryResult(
    val snapshot: TimerSnapshot,
    val remainingMs: Long,
    val isExpiredPendingClaim: Boolean
)

/**
 * Coordinates [TimerStateMachine], [TimerStateStore], and [BackgroundTimerDriver]
 * so session mutations persist across pause and process death.
 */
class TimerSessionManager(
    private val stateMachine: TimerStateMachine,
    private val stateStore: TimerStateStore,
    private val backgroundTimerDriver: BackgroundTimerDriver
) {
    val snapshotFlow: Flow<TimerSnapshot> = stateStore.timerState.map(stateMachine::restore)
    val timerPreferencesFlow: Flow<TimerPreferences> = stateStore.timerPreferences

    suspend fun restoreSnapshot(): TimerSnapshot =
        stateMachine.restore(stateStore.timerState.first())

    suspend fun recoverOnAppOpen(
        taskTitleProvider: suspend (Long) -> String? = { null }
    ): TimerRecoveryResult {
        val persisted = stateStore.timerState.first()
        val snapshot = stateMachine.restore(persisted)
        val isExpired = stateMachine.isExpiredPendingClaim(snapshot)
        val remainingMs = stateMachine.remainingMs(snapshot)
        val taskTitle = snapshot.linkedTaskId?.let { taskTitleProvider(it) }

        when {
            snapshot.status == TimerStatus.RUNNING && !isExpired -> {
                backgroundTimerDriver.start(
                    endEpochMs = checkNotNull(snapshot.endEpochMs),
                    sessionMode = snapshot.mode.name,
                    taskTitle = taskTitle
                )
            }

            snapshot.status == TimerStatus.RUNNING && isExpired -> {
                // Keep DataStore pending-claim state intact until user taps "Claim Rewards".
            }

            snapshot.status == TimerStatus.PAUSED -> {
                backgroundTimerDriver.pause(
                    remainingMs = snapshot.pausedRemainingMs,
                    sessionMode = snapshot.mode.name,
                    taskTitle = taskTitle
                )
            }

            snapshot.status == TimerStatus.IDLE && persisted.timerStatus != TimerStatus.IDLE.name -> {
                stateStore.clearTimerState()
                backgroundTimerDriver.stop()
            }
        }

        return TimerRecoveryResult(
            snapshot = snapshot,
            remainingMs = remainingMs,
            isExpiredPendingClaim = isExpired
        )
    }

    suspend fun startSession(
        mode: SessionMode,
        durationMinutes: Int,
        linkedTaskId: Long? = null,
        selectedCompanionCatId: Long? = null,
        consumedBaitItemId: Long? = null,
        taskTitle: String? = null
    ): TimerSnapshot {
        val current = restoreSnapshot()
        val next = stateMachine.start(
            current = current,
            mode = mode,
            durationMinutes = durationMinutes,
            linkedTaskId = linkedTaskId,
            selectedCompanionCatId = selectedCompanionCatId,
            consumedBaitItemId = consumedBaitItemId
        )
        stateStore.saveTimerState(next.toPersistedState())
        backgroundTimerDriver.start(
            endEpochMs = checkNotNull(next.endEpochMs),
            sessionMode = next.mode.name,
            taskTitle = taskTitle
        )
        return next
    }

    suspend fun pauseSession(taskTitle: String? = null): TimerSnapshot {
        val current = restoreSnapshot()
        val next = stateMachine.pause(current)
        stateStore.saveTimerState(next.toPersistedState())
        backgroundTimerDriver.pause(
            remainingMs = next.pausedRemainingMs,
            sessionMode = next.mode.name,
            taskTitle = taskTitle
        )
        return next
    }

    suspend fun resumeSession(taskTitle: String? = null): TimerSnapshot {
        val current = restoreSnapshot()
        val next = stateMachine.resume(current)
        stateStore.saveTimerState(next.toPersistedState())
        backgroundTimerDriver.resume(
            endEpochMs = checkNotNull(next.endEpochMs),
            sessionMode = next.mode.name,
            taskTitle = taskTitle
        )
        return next
    }

    suspend fun cancelOrGiveUpSession(): AbortOutcome {
        val current = restoreSnapshot()
        val outcome = stateMachine.cancelOrGiveUp(current)
        stateStore.clearTimerState()
        backgroundTimerDriver.stop()
        return outcome
    }

    /**
     * Atomically cancels a FOCUS session only if it is still within the opening Grace Period.
     * Returns null (leaving persisted session state untouched) if the Grace Period has elapsed.
     */
    suspend fun cancelIfInGracePeriod(): AbortOutcome.CancelWithRefund? {
        val current = restoreSnapshot()
        if (current.status == TimerStatus.IDLE) return null
        val outcome = stateMachine.cancelOrGiveUp(current)
        if (outcome !is AbortOutcome.CancelWithRefund) return null
        stateStore.clearTimerState()
        backgroundTimerDriver.stop()
        return outcome
    }

    suspend fun completeSession(): TimerSnapshot {
        val current = restoreSnapshot()
        val next = stateMachine.complete(current)
        stateStore.clearTimerState()
        backgroundTimerDriver.stop()
        return next
    }

    suspend fun fastForwardSession(
        targetRemainingMs: Long = TimerStateMachine.DEBUG_FAST_FORWARD_REMAINING_MS,
        taskTitle: String? = null
    ): TimerSnapshot {
        val current = restoreSnapshot()
        val next = stateMachine.fastForward(current, targetRemainingMs)
        if (next == current) return current
        stateStore.saveTimerState(next.toPersistedState())
        when (next.status) {
            TimerStatus.RUNNING -> backgroundTimerDriver.start(
                endEpochMs = checkNotNull(next.endEpochMs),
                sessionMode = next.mode.name,
                taskTitle = taskTitle
            )

            TimerStatus.PAUSED -> backgroundTimerDriver.pause(
                remainingMs = next.pausedRemainingMs,
                sessionMode = next.mode.name,
                taskTitle = taskTitle
            )

            TimerStatus.IDLE -> Unit
        }
        return next
    }

    suspend fun setDefaultFocusMinutes(minutes: Int) {
        stateStore.setDefaultFocusMinutes(minutes)
    }

    suspend fun setDefaultBreakMinutes(minutes: Int) {
        stateStore.setDefaultBreakMinutes(minutes)
    }
}
