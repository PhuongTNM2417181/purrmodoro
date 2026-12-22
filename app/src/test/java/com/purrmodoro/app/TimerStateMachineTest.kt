package com.purrmodoro.app

import com.purrmodoro.app.core.platform.BackgroundTimerDriver
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.data.local.datastore.TimerPersistedState
import com.purrmodoro.app.data.local.datastore.TimerPreferences
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.feature.pomodoro.domain.AbortOutcome
import com.purrmodoro.app.feature.pomodoro.domain.TimerSessionManager
import com.purrmodoro.app.feature.pomodoro.domain.TimerSnapshot
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateMachine
import com.purrmodoro.app.feature.pomodoro.domain.TimerStateStore
import com.purrmodoro.app.feature.pomodoro.domain.TimerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateMachineTest {

    private class FakeClockProvider(var now: Long = 1_000_000L) : ClockProvider {
        override fun nowEpochMs(): Long = now
    }

    private class FakeTimerStateStore(
        initialState: TimerPersistedState = TimerPersistedState()
    ) : TimerStateStore {
        private val stateFlow = MutableStateFlow(initialState)
        private val prefsFlow = MutableStateFlow(TimerPreferences())

        var clearCount: Int = 0
            private set

        override val timerState: Flow<TimerPersistedState> = stateFlow
        override val timerPreferences: Flow<TimerPreferences> = prefsFlow

        override suspend fun saveTimerState(state: TimerPersistedState) {
            stateFlow.value = state
        }

        override suspend fun clearTimerState() {
            clearCount += 1
            val current = stateFlow.value
            stateFlow.value = current.copy(
                timerStatus = TimerStatus.IDLE.name,
                pausedRemainingMs = 0L,
                endEpochMs = null,
                startedEpochMs = null,
                linkedTaskId = null,
                consumedBaitItemId = null
            )
        }

        override suspend fun setDefaultFocusMinutes(minutes: Int) {
            prefsFlow.value = prefsFlow.value.copy(defaultFocusMinutes = minutes)
        }

        override suspend fun setDefaultBreakMinutes(minutes: Int) {
            prefsFlow.value = prefsFlow.value.copy(defaultBreakMinutes = minutes)
        }

        fun current(): TimerPersistedState = stateFlow.value
    }

    private class FakeBackgroundTimerDriver : BackgroundTimerDriver {
        sealed interface Call {
            data class Start(val endEpochMs: Long, val sessionMode: String, val taskTitle: String?) : Call
            data class Pause(val remainingMs: Long, val sessionMode: String, val taskTitle: String?) : Call
            data class Resume(val endEpochMs: Long, val sessionMode: String, val taskTitle: String?) : Call
            data object Stop : Call
        }

        val calls = mutableListOf<Call>()

        override fun start(endEpochMs: Long, sessionMode: String, taskTitle: String?) {
            calls.add(Call.Start(endEpochMs, sessionMode, taskTitle))
        }

        override fun pause(remainingMs: Long, sessionMode: String, taskTitle: String?) {
            calls.add(Call.Pause(remainingMs, sessionMode, taskTitle))
        }

        override fun resume(endEpochMs: Long, sessionMode: String, taskTitle: String?) {
            calls.add(Call.Resume(endEpochMs, sessionMode, taskTitle))
        }

        override fun stop() {
            calls.add(Call.Stop)
        }
    }

    @Test
    fun startSupportsValidFocusAndBreakBoundsAndRejectsOutOfBounds() {
        val clock = FakeClockProvider(now = 10_000L)
        val machine = TimerStateMachine(clock)

        val focusMin = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = EconomyConfig.MIN_FOCUS_MINUTES,
            linkedTaskId = 42L,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 2L
        )
        assertEquals(TimerStatus.RUNNING, focusMin.status)
        assertEquals(SessionMode.FOCUS, focusMin.mode)
        assertEquals(25 * 60, focusMin.plannedDurationSec)
        assertEquals(10_000L + 25 * 60_000L, focusMin.endEpochMs)
        assertEquals(42L, focusMin.linkedTaskId)
        assertEquals(1L, focusMin.selectedCompanionCatId)
        assertEquals(2L, focusMin.consumedBaitItemId)

        val focusMax = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = EconomyConfig.MAX_FOCUS_MINUTES,
            selectedCompanionCatId = 1L
        )
        assertEquals(300 * 60, focusMax.plannedDurationSec)
        assertEquals(10_000L + 300 * 60_000L, focusMax.endEpochMs)

        val breakMin = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.BREAK,
            durationMinutes = EconomyConfig.MIN_BREAK_MINUTES
        )
        assertEquals(SessionMode.BREAK, breakMin.mode)
        assertEquals(5 * 60, breakMin.plannedDurationSec)

        val breakMax = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.BREAK,
            durationMinutes = EconomyConfig.MAX_BREAK_MINUTES
        )
        assertEquals(60 * 60, breakMax.plannedDurationSec)

        assertThrows(IllegalArgumentException::class.java) {
            machine.start(TimerSnapshot(), SessionMode.FOCUS, 24, selectedCompanionCatId = 1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            machine.start(TimerSnapshot(), SessionMode.FOCUS, 301, selectedCompanionCatId = 1L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            machine.start(TimerSnapshot(), SessionMode.BREAK, 4)
        }
        assertThrows(IllegalArgumentException::class.java) {
            machine.start(TimerSnapshot(), SessionMode.BREAK, 61)
        }
    }

    @Test
    fun singleSessionInvariantRejectsStartWhenRunningOrPaused() {
        val clock = FakeClockProvider(now = 5_000L)
        val machine = TimerStateMachine(clock)

        val running = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L
        )

        assertThrows(IllegalStateException::class.java) {
            machine.start(running, SessionMode.FOCUS, 25, selectedCompanionCatId = 1L)
        }

        clock.now += 10_000L
        val paused = machine.pause(running)

        assertThrows(IllegalStateException::class.java) {
            machine.start(paused, SessionMode.BREAK, 5)
        }
    }

    @Test
    fun pauseRejectsExpiredRunningSessionPendingClaim() {
        val clock = FakeClockProvider(now = 1_000L)
        val machine = TimerStateMachine(clock)
        val running = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L
        )
        clock.now = running.endEpochMs!!

        assertTrue(machine.isExpiredPendingClaim(running))
        assertThrows(IllegalStateException::class.java) {
            machine.pause(running)
        }
    }

    @Test
    fun pauseAndResumePreserveRemainingTimeAcrossLongPause() {
        val clock = FakeClockProvider(now = 100_000L)
        val machine = TimerStateMachine(clock)

        val running = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L
        )
        val expectedDurationMs = 25 * 60_000L

        // Advance 45s active
        clock.now += 45_000L
        val paused = machine.pause(running)
        assertEquals(TimerStatus.PAUSED, paused.status)
        assertNull(paused.endEpochMs)
        assertEquals(expectedDurationMs - 45_000L, paused.pausedRemainingMs)

        // Stay paused for 10 minutes; remaining time must not decrease
        clock.now += 10 * 60_000L
        assertEquals(expectedDurationMs - 45_000L, machine.remainingMs(paused))
        assertEquals(45_000L, machine.activeElapsedMs(paused))

        val resumed = machine.resume(paused)
        assertEquals(TimerStatus.RUNNING, resumed.status)
        assertEquals(0L, resumed.pausedRemainingMs)
        assertEquals(clock.now + (expectedDurationMs - 45_000L), resumed.endEpochMs)
        assertEquals(expectedDurationMs - 45_000L, machine.remainingMs(resumed))
    }

    @Test
    fun breakIsolationAndSoloRecoveryBaitConstraint() {
        val clock = FakeClockProvider(now = 2_000L)
        val machine = TimerStateMachine(clock)

        // Break strips task, companion, and bait even if passed
        val breakSession = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.BREAK,
            durationMinutes = 5,
            linkedTaskId = 99L,
            selectedCompanionCatId = 3L,
            consumedBaitItemId = 2L
        )
        assertNull(breakSession.linkedTaskId)
        assertNull(breakSession.selectedCompanionCatId)
        assertNull(breakSession.consumedBaitItemId)

        // Solo Recovery (companion == null) allows bait == null
        val soloFocus = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 30,
            selectedCompanionCatId = null,
            consumedBaitItemId = null
        )
        assertNull(soloFocus.selectedCompanionCatId)
        assertNull(soloFocus.consumedBaitItemId)

        // Solo Recovery rejects non-null bait
        assertThrows(IllegalArgumentException::class.java) {
            machine.start(
                current = TimerSnapshot(),
                mode = SessionMode.FOCUS,
                durationMinutes = 25,
                selectedCompanionCatId = null,
                consumedBaitItemId = 2L
            )
        }
    }

    @Test
    fun gracePeriodCancelRefundsWithin15SecondsActiveElapsedIncludingBoundaries() {
        val clock = FakeClockProvider(now = 1_000_000L)
        val machine = TimerStateMachine(clock)

        // 0ms active elapsed -> CancelWithRefund
        val start0 = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 3L
        )
        assertTrue(machine.isInGracePeriod(start0))
        val outcome0 = machine.cancelOrGiveUp(start0)
        assertTrue(outcome0 is AbortOutcome.CancelWithRefund)
        assertEquals(3L, (outcome0 as AbortOutcome.CancelWithRefund).refundedBaitItemId)
        assertEquals(TimerStatus.IDLE, outcome0.nextSnapshot.status)

        // 10_000ms active elapsed -> CancelWithRefund
        clock.now = 2_000_000L
        val start10 = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 2L
        )
        clock.now += 10_000L
        assertTrue(machine.isInGracePeriod(start10))
        val outcome10 = machine.cancelOrGiveUp(start10)
        assertTrue(outcome10 is AbortOutcome.CancelWithRefund)
        assertEquals(2L, (outcome10 as AbortOutcome.CancelWithRefund).refundedBaitItemId)

        // Exactly 15_000ms active elapsed -> still within Grace Period
        clock.now = 3_000_000L
        val start15 = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 2L
        )
        clock.now += 15_000L
        assertTrue(machine.isInGracePeriod(start15))
        val outcome15 = machine.cancelOrGiveUp(start15)
        assertTrue(outcome15 is AbortOutcome.CancelWithRefund)
    }

    @Test
    fun gracePeriodExcludesPausedDuration() {
        val clock = FakeClockProvider(now = 50_000L)
        val machine = TimerStateMachine(clock)

        val running = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 2L
        )

        // Active 5s -> Pause
        clock.now += 5_000L
        val paused = machine.pause(running)

        // Stay paused for 60s; cancelling while PAUSED must still be free CancelWithRefund
        clock.now += 60_000L
        assertTrue(machine.isInGracePeriod(paused))
        val cancelWhilePaused = machine.cancelOrGiveUp(paused)
        assertTrue(cancelWhilePaused is AbortOutcome.CancelWithRefund)
        assertEquals(2L, (cancelWhilePaused as AbortOutcome.CancelWithRefund).refundedBaitItemId)

        // Resume and run another 10s -> total active = 15_000ms (75s wall clock) -> still Grace Period
        val resumed = machine.resume(paused)
        clock.now += 10_000L
        assertEquals(15_000L, machine.activeElapsedMs(resumed))
        assertTrue(machine.isInGracePeriod(resumed))
        val cancelAt15sActive = machine.cancelOrGiveUp(resumed)
        assertTrue(cancelAt15sActive is AbortOutcome.CancelWithRefund)

        // Advance 1ms past 15s active -> now GiveUpWithPenalty
        clock.now += 1L
        assertEquals(15_001L, machine.activeElapsedMs(resumed))
        assertFalse(machine.isInGracePeriod(resumed))
        val giveUpAfterPause = machine.cancelOrGiveUp(resumed)
        assertTrue(giveUpAfterPause is AbortOutcome.GiveUpWithPenalty)
        val penaltyOutcome = giveUpAfterPause as AbortOutcome.GiveUpWithPenalty
        assertEquals(EconomyConfig.GIVE_UP_HP_PENALTY, penaltyOutcome.hpPenalty)
        assertEquals(1L, penaltyOutcome.companionCatId)
    }

    @Test
    fun postGraceGiveUpAndSoloRecoveryAndBreakSkipOutcomes() {
        val clock = FakeClockProvider(now = 10_000L)
        val machine = TimerStateMachine(clock)

        // Direct 15_001ms active elapsed -> GiveUpWithPenalty(-20 HP)
        val focusWithCat = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            linkedTaskId = 7L,
            selectedCompanionCatId = 5L,
            consumedBaitItemId = 3L
        )
        clock.now += 15_001L
        assertFalse(machine.isInGracePeriod(focusWithCat))
        val giveUp = machine.cancelOrGiveUp(focusWithCat) as AbortOutcome.GiveUpWithPenalty
        assertEquals(5L, giveUp.companionCatId)
        assertEquals(EconomyConfig.GIVE_UP_HP_PENALTY, giveUp.hpPenalty)
        assertEquals(15, giveUp.actualDurationSec)
        assertEquals(25 * 60, giveUp.plannedDurationSec)
        assertEquals(7L, giveUp.linkedTaskId)
        assertEquals(3L, giveUp.consumedBaitItemId)
        assertEquals(TimerStatus.IDLE, giveUp.nextSnapshot.status)

        // Solo Recovery post-Grace Give Up -> 0 HP penalty
        val soloFocus = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = null,
            consumedBaitItemId = null
        )
        clock.now += 20_000L
        val soloGiveUp = machine.cancelOrGiveUp(soloFocus) as AbortOutcome.GiveUpWithPenalty
        assertNull(soloGiveUp.companionCatId)
        assertEquals(0, soloGiveUp.hpPenalty)
        assertEquals(20, soloGiveUp.actualDurationSec)

        // Break abort -> SkipBreak
        val breakSession = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.BREAK,
            durationMinutes = 5
        )
        clock.now += 4_000L
        val skip = machine.cancelOrGiveUp(breakSession) as AbortOutcome.SkipBreak
        assertEquals(4, skip.actualDurationSec)
        assertEquals(5 * 60, skip.plannedDurationSec)
        assertEquals(TimerStatus.IDLE, skip.nextSnapshot.status)
    }

    @Test
    fun completeRequiresRunningAndReachedEndEpochMs() {
        val clock = FakeClockProvider(now = 1_000L)
        val machine = TimerStateMachine(clock)

        val running = machine.start(
            current = TimerSnapshot(),
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            linkedTaskId = 12L,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 2L
        )
        assertFalse(machine.isExpiredPendingClaim(running))

        // Before endEpochMs -> complete fails
        clock.now = checkNotNull(running.endEpochMs) - 1L
        assertThrows(IllegalStateException::class.java) {
            machine.complete(running)
        }

        // Paused -> complete fails
        val paused = machine.pause(running)
        assertThrows(IllegalStateException::class.java) {
            machine.complete(paused)
        }

        // At or past endEpochMs while RUNNING -> complete succeeds
        clock.now = checkNotNull(running.endEpochMs)
        assertTrue(machine.isExpiredPendingClaim(running))
        val completed = machine.complete(running)
        assertEquals(TimerStatus.IDLE, completed.status)
        assertNull(completed.endEpochMs)
        assertNull(completed.linkedTaskId)
        assertNull(completed.consumedBaitItemId)
        assertEquals(1L, completed.selectedCompanionCatId)
    }

    @Test
    fun restoreRecoversRunningExpiredPausedAndCorruptedStatesViaClockProvider() {
        val clock = FakeClockProvider(now = 500_000L)
        val machine = TimerStateMachine(clock)

        // In-progress RUNNING restored after process death
        val inProgress = machine.restore(
            TimerPersistedState(
                timerStatus = "RUNNING",
                sessionMode = "FOCUS",
                endEpochMs = 800_000L,
                pausedRemainingMs = 0L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 100_000L,
                linkedTaskId = 9L,
                selectedCompanionCatId = 2L,
                consumedBaitItemId = 3L
            )
        )
        assertEquals(TimerStatus.RUNNING, inProgress.status)
        assertEquals(300_000L, machine.remainingMs(inProgress))
        assertFalse(machine.isExpiredPendingClaim(inProgress))
        assertEquals(9L, inProgress.linkedTaskId)
        assertEquals(2L, inProgress.selectedCompanionCatId)
        assertEquals(3L, inProgress.consumedBaitItemId)

        // Expired RUNNING -> stays RUNNING with 0ms remaining and isExpiredPendingClaim == true
        clock.now = 900_000L
        val expired = machine.restore(
            TimerPersistedState(
                timerStatus = "RUNNING",
                sessionMode = "FOCUS",
                endEpochMs = 800_000L,
                plannedDurationSec = 25 * 60,
                startedEpochMs = 100_000L,
                selectedCompanionCatId = 1L
            )
        )
        assertEquals(TimerStatus.RUNNING, expired.status)
        assertEquals(0L, machine.remainingMs(expired))
        assertTrue(machine.isExpiredPendingClaim(expired))

        // PAUSED -> preserves pausedRemainingMs regardless of clock advance
        clock.now = 9_999_999L
        val paused = machine.restore(
            TimerPersistedState(
                timerStatus = "PAUSED",
                sessionMode = "BREAK",
                endEpochMs = null,
                pausedRemainingMs = 123_456L,
                plannedDurationSec = 5 * 60,
                startedEpochMs = 100_000L
            )
        )
        assertEquals(TimerStatus.PAUSED, paused.status)
        assertEquals(SessionMode.BREAK, paused.mode)
        assertEquals(123_456L, machine.remainingMs(paused))
        assertFalse(machine.isExpiredPendingClaim(paused))

        // Corrupted RUNNING (endEpochMs == null) -> safe fallback to IDLE
        val corrupted = machine.restore(
            TimerPersistedState(
                timerStatus = "RUNNING",
                sessionMode = "FOCUS",
                endEpochMs = null,
                plannedDurationSec = 25 * 60
            )
        )
        assertEquals(TimerStatus.IDLE, corrupted.status)
        assertNull(corrupted.endEpochMs)
    }

    @Test
    fun sessionManagerPersistsLifecycleAndHandlesAppReopenRecovery() = runTest {
        val clock = FakeClockProvider(now = 1_000_000L)
        val machine = TimerStateMachine(clock)
        val store = FakeTimerStateStore()
        val driver = FakeBackgroundTimerDriver()
        val manager = TimerSessionManager(machine, store, driver)

        val started = manager.startSession(
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            linkedTaskId = 11L,
            selectedCompanionCatId = 1L,
            consumedBaitItemId = 2L,
            taskTitle = "Study Kotlin"
        )
        assertEquals(TimerStatus.RUNNING, started.status)
        assertEquals("RUNNING", store.current().timerStatus)
        assertEquals(
            FakeBackgroundTimerDriver.Call.Start(
                endEpochMs = 1_000_000L + 25 * 60_000L,
                sessionMode = "FOCUS",
                taskTitle = "Study Kotlin"
            ),
            driver.calls.last()
        )

        // Pause -> persists PAUSED & calls driver.pause
        clock.now += 10_000L
        val paused = manager.pauseSession(taskTitle = "Study Kotlin")
        assertEquals(TimerStatus.PAUSED, paused.status)
        assertEquals("PAUSED", store.current().timerStatus)
        assertEquals(25 * 60_000L - 10_000L, store.current().pausedRemainingMs)
        assertEquals(
            FakeBackgroundTimerDriver.Call.Pause(
                remainingMs = 25 * 60_000L - 10_000L,
                sessionMode = "FOCUS",
                taskTitle = "Study Kotlin"
            ),
            driver.calls.last()
        )

        // Resume -> persists RUNNING & calls driver.resume
        clock.now += 30_000L
        val resumed = manager.resumeSession(taskTitle = "Study Kotlin")
        assertEquals(TimerStatus.RUNNING, resumed.status)
        assertEquals("RUNNING", store.current().timerStatus)
        val expectedEnd = clock.now + (25 * 60_000L - 10_000L)
        assertEquals(expectedEnd, store.current().endEpochMs)
        assertEquals(
            FakeBackgroundTimerDriver.Call.Resume(
                endEpochMs = expectedEnd,
                sessionMode = "FOCUS",
                taskTitle = "Study Kotlin"
            ),
            driver.calls.last()
        )

        // Cancel within Grace Period (10s active <= 15s) -> clears store & stops driver
        val abortOutcome = manager.cancelOrGiveUpSession()
        assertTrue(abortOutcome is AbortOutcome.CancelWithRefund)
        assertEquals("IDLE", store.current().timerStatus)
        assertEquals(FakeBackgroundTimerDriver.Call.Stop, driver.calls.last())

        // Simulated process death while in progress -> recoverOnAppOpen restarts driver
        val inProgressEnd = clock.now + 120_000L
        store.saveTimerState(
            TimerPersistedState(
                timerStatus = "RUNNING",
                sessionMode = "FOCUS",
                endEpochMs = inProgressEnd,
                plannedDurationSec = 25 * 60,
                startedEpochMs = clock.now - 60_000L,
                linkedTaskId = 15L,
                selectedCompanionCatId = 1L
            )
        )
        val callCountBeforeInProgressRecovery = driver.calls.size
        val inProgressRecovery = manager.recoverOnAppOpen { id -> if (id == 15L) "Write Docs" else null }
        assertFalse(inProgressRecovery.isExpiredPendingClaim)
        assertEquals(120_000L, inProgressRecovery.remainingMs)
        assertEquals(callCountBeforeInProgressRecovery + 1, driver.calls.size)
        assertEquals(
            FakeBackgroundTimerDriver.Call.Start(inProgressEnd, "FOCUS", "Write Docs"),
            driver.calls.last()
        )

        // Simulated process death past endEpochMs -> recoverOnAppOpen preserves pending claim
        clock.now = inProgressEnd + 5_000L
        val callCountBeforeExpiredRecovery = driver.calls.size
        val expiredRecovery = manager.recoverOnAppOpen()
        assertTrue(expiredRecovery.isExpiredPendingClaim)
        assertEquals(0L, expiredRecovery.remainingMs)
        assertEquals("RUNNING", store.current().timerStatus)
        assertEquals(callCountBeforeExpiredRecovery, driver.calls.size)

        // Claim rewards -> completeSession clears DataStore and stops driver
        val completed = manager.completeSession()
        assertEquals(TimerStatus.IDLE, completed.status)
        assertEquals("IDLE", store.current().timerStatus)
        assertEquals(FakeBackgroundTimerDriver.Call.Stop, driver.calls.last())
    }

    @Test
    fun fastForwardUpdatesRunningAndPausedAndRejectsIdle() = runTest {
        val clock = FakeClockProvider(now = 1_000_000L)
        val machine = TimerStateMachine(clock)
        val store = FakeTimerStateStore()
        val driver = FakeBackgroundTimerDriver()
        val manager = TimerSessionManager(machine, store, driver)

        // IDLE throws IllegalStateException
        assertThrows(IllegalStateException::class.java) {
            machine.fastForward(TimerSnapshot())
        }

        // RUNNING -> jumps to 3_000ms remaining and exits Grace Period
        val running = manager.startSession(
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            linkedTaskId = 7L,
            selectedCompanionCatId = 1L,
            taskTitle = "Fast Forward Test"
        )
        assertTrue(machine.isInGracePeriod(running))

        val ffRunning = manager.fastForwardSession(taskTitle = "Fast Forward Test")
        assertEquals(TimerStatus.RUNNING, ffRunning.status)
        assertEquals(clock.now + TimerStateMachine.DEBUG_FAST_FORWARD_REMAINING_MS, ffRunning.endEpochMs)
        assertEquals(3_000L, machine.remainingMs(ffRunning))
        assertFalse(machine.isInGracePeriod(ffRunning))
        assertEquals(ffRunning.endEpochMs, store.current().endEpochMs)
        assertEquals(
            FakeBackgroundTimerDriver.Call.Start(
                endEpochMs = checkNotNull(ffRunning.endEpochMs),
                sessionMode = "FOCUS",
                taskTitle = "Fast Forward Test"
            ),
            driver.calls.last()
        )

        // Does not add time if remaining <= targetRemainingMs
        clock.now += 1_500L
        val callsBeforeNoOp = driver.calls.size
        val noOp = manager.fastForwardSession(taskTitle = "Fast Forward Test")
        assertEquals(ffRunning, noOp)
        assertEquals(1_500L, machine.remainingMs(noOp))
        assertEquals(callsBeforeNoOp, driver.calls.size)

        // PAUSED -> sets pausedRemainingMs to 3_000ms and notifies driver.pause
        manager.cancelOrGiveUpSession()
        clock.now = 2_000_000L
        manager.startSession(
            mode = SessionMode.FOCUS,
            durationMinutes = 25,
            selectedCompanionCatId = 1L,
            taskTitle = "Paused FF"
        )
        clock.now += 2_000L
        val paused = manager.pauseSession(taskTitle = "Paused FF")
        assertTrue(machine.isInGracePeriod(paused))

        val ffPaused = manager.fastForwardSession(taskTitle = "Paused FF")
        assertEquals(TimerStatus.PAUSED, ffPaused.status)
        assertNull(ffPaused.endEpochMs)
        assertEquals(3_000L, ffPaused.pausedRemainingMs)
        assertFalse(machine.isInGracePeriod(ffPaused))
        assertEquals(3_000L, store.current().pausedRemainingMs)
        assertEquals(
            FakeBackgroundTimerDriver.Call.Pause(
                remainingMs = 3_000L,
                sessionMode = "FOCUS",
                taskTitle = "Paused FF"
            ),
            driver.calls.last()
        )
    }
}
