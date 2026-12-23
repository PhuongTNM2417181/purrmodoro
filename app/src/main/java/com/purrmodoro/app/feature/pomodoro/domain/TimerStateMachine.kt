package com.purrmodoro.app.feature.pomodoro.domain

import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.data.local.datastore.TimerPersistedState
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class TimerSnapshot(
    val status: TimerStatus = TimerStatus.IDLE,
    val mode: SessionMode = SessionMode.FOCUS,
    val plannedDurationSec: Int = EconomyConfig.MIN_FOCUS_MINUTES * 60,
    val endEpochMs: Long? = null,
    val pausedRemainingMs: Long = 0L,
    val startedEpochMs: Long? = null,
    val linkedTaskId: Long? = null,
    val selectedCompanionCatId: Long? = null,
    val consumedBaitItemId: Long? = null
) {
    val plannedDurationMs: Long
        get() = plannedDurationSec * 1_000L

    fun remainingMs(nowEpochMs: Long): Long = when (status) {
        TimerStatus.RUNNING -> ((endEpochMs ?: nowEpochMs) - nowEpochMs).coerceAtLeast(0L)
        TimerStatus.PAUSED -> pausedRemainingMs.coerceAtLeast(0L)
        TimerStatus.IDLE -> plannedDurationMs.coerceAtLeast(0L)
    }

    fun activeElapsedMs(nowEpochMs: Long): Long = when (status) {
        TimerStatus.IDLE -> 0L
        TimerStatus.RUNNING, TimerStatus.PAUSED ->
            (plannedDurationMs - remainingMs(nowEpochMs)).coerceIn(0L, plannedDurationMs)
    }

    fun isInGracePeriod(nowEpochMs: Long): Boolean =
        status != TimerStatus.IDLE &&
            mode == SessionMode.FOCUS &&
            activeElapsedMs(nowEpochMs) <= TimerStateMachine.GRACE_PERIOD_MS

    fun isExpiredPendingClaim(nowEpochMs: Long): Boolean =
        status == TimerStatus.RUNNING &&
            endEpochMs != null &&
            nowEpochMs >= endEpochMs

    fun toPersistedState(): TimerPersistedState = TimerPersistedState(
        timerStatus = status.name,
        sessionMode = mode.name,
        endEpochMs = endEpochMs,
        pausedRemainingMs = pausedRemainingMs,
        plannedDurationSec = plannedDurationSec,
        startedEpochMs = startedEpochMs,
        linkedTaskId = linkedTaskId,
        selectedCompanionCatId = selectedCompanionCatId,
        consumedBaitItemId = consumedBaitItemId
    )
}

sealed interface AbortOutcome {
    val nextSnapshot: TimerSnapshot

    data class CancelWithRefund(
        override val nextSnapshot: TimerSnapshot,
        val refundedBaitItemId: Long?
    ) : AbortOutcome

    data class GiveUpWithPenalty(
        override val nextSnapshot: TimerSnapshot,
        val companionCatId: Long?,
        val hpPenalty: Int,
        val actualDurationSec: Int,
        val plannedDurationSec: Int,
        val startedEpochMs: Long,
        val endedEpochMs: Long,
        val linkedTaskId: Long?,
        val consumedBaitItemId: Long?
    ) : AbortOutcome

    data class SkipBreak(
        override val nextSnapshot: TimerSnapshot,
        val actualDurationSec: Int,
        val plannedDurationSec: Int,
        val startedEpochMs: Long,
        val endedEpochMs: Long
    ) : AbortOutcome
}

/**
 * Pure-Kotlin Pomodoro timer state machine with single-session enforcement,
 * epoch-based remaining time via [ClockProvider], and active-elapsed 15s Grace Period.
 */
class TimerStateMachine(private val clockProvider: ClockProvider) {

    fun restore(persisted: TimerPersistedState): TimerSnapshot {
        val parsedMode = SessionMode.entries.firstOrNull { it.name == persisted.sessionMode }
            ?: SessionMode.FOCUS
        val rawStatus = TimerStatus.entries.firstOrNull { it.name == persisted.timerStatus }
            ?: TimerStatus.IDLE

        val minSec = if (parsedMode == SessionMode.FOCUS) {
            EconomyConfig.MIN_FOCUS_MINUTES * 60
        } else {
            EconomyConfig.MIN_BREAK_MINUTES * 60
        }
        val maxSec = if (parsedMode == SessionMode.FOCUS) {
            EconomyConfig.MAX_FOCUS_MINUTES * 60
        } else {
            EconomyConfig.MAX_BREAK_MINUTES * 60
        }
        val safeDurationSec = persisted.plannedDurationSec.coerceIn(minSec, maxSec)

        return when {
            rawStatus == TimerStatus.RUNNING && persisted.endEpochMs != null -> TimerSnapshot(
                status = TimerStatus.RUNNING,
                mode = parsedMode,
                plannedDurationSec = safeDurationSec,
                endEpochMs = persisted.endEpochMs,
                pausedRemainingMs = 0L,
                startedEpochMs = persisted.startedEpochMs,
                linkedTaskId = persisted.linkedTaskId,
                selectedCompanionCatId = persisted.selectedCompanionCatId,
                consumedBaitItemId = persisted.consumedBaitItemId
            )

            rawStatus == TimerStatus.PAUSED -> TimerSnapshot(
                status = TimerStatus.PAUSED,
                mode = parsedMode,
                plannedDurationSec = safeDurationSec,
                endEpochMs = null,
                pausedRemainingMs = persisted.pausedRemainingMs.coerceAtLeast(0L),
                startedEpochMs = persisted.startedEpochMs,
                linkedTaskId = persisted.linkedTaskId,
                selectedCompanionCatId = persisted.selectedCompanionCatId,
                consumedBaitItemId = persisted.consumedBaitItemId
            )

            else -> TimerSnapshot(
                status = TimerStatus.IDLE,
                mode = parsedMode,
                plannedDurationSec = safeDurationSec,
                endEpochMs = null,
                pausedRemainingMs = 0L,
                startedEpochMs = null,
                linkedTaskId = null,
                selectedCompanionCatId = persisted.selectedCompanionCatId,
                consumedBaitItemId = null
            )
        }
    }

    fun start(
        current: TimerSnapshot,
        mode: SessionMode,
        durationMinutes: Int,
        linkedTaskId: Long? = null,
        selectedCompanionCatId: Long? = null,
        consumedBaitItemId: Long? = null
    ): TimerSnapshot {
        check(current.status == TimerStatus.IDLE) {
            "Cannot start a new timer session while current status is ${current.status}."
        }

        when (mode) {
            SessionMode.FOCUS -> {
                require(durationMinutes in EconomyConfig.MIN_FOCUS_MINUTES..EconomyConfig.MAX_FOCUS_MINUTES) {
                    "Focus duration ($durationMinutes m) must be in ${EconomyConfig.MIN_FOCUS_MINUTES}..${EconomyConfig.MAX_FOCUS_MINUTES}."
                }
                if (selectedCompanionCatId == null) {
                    require(consumedBaitItemId == null) {
                        "Bait must be null in Solo Recovery Focus Mode."
                    }
                }
            }

            SessionMode.BREAK -> {
                require(durationMinutes in EconomyConfig.MIN_BREAK_MINUTES..EconomyConfig.MAX_BREAK_MINUTES) {
                    "Break duration ($durationMinutes m) must be in ${EconomyConfig.MIN_BREAK_MINUTES}..${EconomyConfig.MAX_BREAK_MINUTES}."
                }
            }
        }

        val now = clockProvider.nowEpochMs()
        val plannedDurationSec = durationMinutes * 60
        val endEpochMs = now + plannedDurationSec * 1_000L

        return TimerSnapshot(
            status = TimerStatus.RUNNING,
            mode = mode,
            plannedDurationSec = plannedDurationSec,
            endEpochMs = endEpochMs,
            pausedRemainingMs = 0L,
            startedEpochMs = now,
            linkedTaskId = if (mode == SessionMode.FOCUS) linkedTaskId else null,
            selectedCompanionCatId = if (mode == SessionMode.FOCUS) selectedCompanionCatId else null,
            consumedBaitItemId = if (mode == SessionMode.FOCUS) consumedBaitItemId else null
        )
    }

    fun pause(current: TimerSnapshot): TimerSnapshot {
        check(current.status == TimerStatus.RUNNING) {
            "Cannot pause timer when status is ${current.status}."
        }
        check(!isExpiredPendingClaim(current)) {
            "Cannot pause an expired timer pending claim."
        }
        val endEpochMs = checkNotNull(current.endEpochMs) {
            "RUNNING timer must have non-null endEpochMs."
        }
        val now = clockProvider.nowEpochMs()
        val remaining = (endEpochMs - now).coerceAtLeast(0L)

        return current.copy(
            status = TimerStatus.PAUSED,
            endEpochMs = null,
            pausedRemainingMs = remaining
        )
    }

    fun resume(current: TimerSnapshot): TimerSnapshot {
        check(current.status == TimerStatus.PAUSED) {
            "Cannot resume timer when status is ${current.status}."
        }
        val now = clockProvider.nowEpochMs()
        val remaining = current.pausedRemainingMs.coerceAtLeast(0L)

        return current.copy(
            status = TimerStatus.RUNNING,
            endEpochMs = now + remaining,
            pausedRemainingMs = 0L
        )
    }

    fun cancelOrGiveUp(current: TimerSnapshot): AbortOutcome {
        check(current.status != TimerStatus.IDLE) {
            "Cannot cancel or give up when timer is IDLE."
        }

        val now = clockProvider.nowEpochMs()
        val idle = toIdleSnapshot(current)
        val startedAt = current.startedEpochMs ?: now
        val endedAt = maxOf(startedAt, now)
        val actualDurationSec = (current.activeElapsedMs(now) / 1_000L)
            .toInt()
            .coerceIn(0, current.plannedDurationSec)

        if (current.mode == SessionMode.BREAK) {
            return AbortOutcome.SkipBreak(
                nextSnapshot = idle,
                actualDurationSec = actualDurationSec,
                plannedDurationSec = current.plannedDurationSec,
                startedEpochMs = startedAt,
                endedEpochMs = endedAt
            )
        }

        return if (current.isInGracePeriod(now)) {
            AbortOutcome.CancelWithRefund(
                nextSnapshot = idle,
                refundedBaitItemId = current.consumedBaitItemId
            )
        } else {
            val hpPenalty = if (current.selectedCompanionCatId != null) {
                EconomyConfig.GIVE_UP_HP_PENALTY
            } else {
                0
            }
            AbortOutcome.GiveUpWithPenalty(
                nextSnapshot = idle,
                companionCatId = current.selectedCompanionCatId,
                hpPenalty = hpPenalty,
                actualDurationSec = actualDurationSec,
                plannedDurationSec = current.plannedDurationSec,
                startedEpochMs = startedAt,
                endedEpochMs = endedAt,
                linkedTaskId = current.linkedTaskId,
                consumedBaitItemId = current.consumedBaitItemId
            )
        }
    }

    fun complete(current: TimerSnapshot): TimerSnapshot {
        check(current.status == TimerStatus.RUNNING && isExpiredPendingClaim(current)) {
            "Cannot complete timer before endEpochMs is reached in RUNNING state."
        }
        return toIdleSnapshot(current)
    }

    fun fastForward(
        current: TimerSnapshot,
        targetRemainingMs: Long = DEBUG_FAST_FORWARD_REMAINING_MS
    ): TimerSnapshot {
        check(current.status != TimerStatus.IDLE) {
            "Cannot fast-forward timer when status is IDLE."
        }
        val now = clockProvider.nowEpochMs()
        val currentRemaining = current.remainingMs(now)
        val clampedTarget = targetRemainingMs.coerceIn(1_000L, current.plannedDurationMs)
        if (currentRemaining <= clampedTarget) {
            return current
        }
        return when (current.status) {
            TimerStatus.RUNNING -> current.copy(
                endEpochMs = now + clampedTarget,
                pausedRemainingMs = 0L
            )

            TimerStatus.PAUSED -> current.copy(
                endEpochMs = null,
                pausedRemainingMs = clampedTarget
            )

            TimerStatus.IDLE -> current
        }
    }

    fun remainingMs(current: TimerSnapshot): Long =
        current.remainingMs(clockProvider.nowEpochMs())

    fun activeElapsedMs(current: TimerSnapshot): Long =
        current.activeElapsedMs(clockProvider.nowEpochMs())

    fun isInGracePeriod(current: TimerSnapshot): Boolean =
        current.isInGracePeriod(clockProvider.nowEpochMs())

    fun isExpiredPendingClaim(current: TimerSnapshot): Boolean =
        current.isExpiredPendingClaim(clockProvider.nowEpochMs())

    private fun toIdleSnapshot(current: TimerSnapshot): TimerSnapshot = TimerSnapshot(
        status = TimerStatus.IDLE,
        mode = current.mode,
        plannedDurationSec = current.plannedDurationSec,
        endEpochMs = null,
        pausedRemainingMs = 0L,
        startedEpochMs = null,
        linkedTaskId = null,
        selectedCompanionCatId = current.selectedCompanionCatId,
        consumedBaitItemId = null
    )

    companion object {
        val GRACE_PERIOD_MS: Long = EconomyConfig.FOCUS_GRACE_PERIOD_SECONDS * 1_000L
        const val DEBUG_FAST_FORWARD_REMAINING_MS: Long = 3_000L
    }
}
