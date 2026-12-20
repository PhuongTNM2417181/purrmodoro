package com.purrmodoro.app

import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.TaskBonusIneligibilityReason
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.domain.tasks.KotlinxLocalDateResolver
import com.purrmodoro.app.domain.tasks.TaskRewardPolicy
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskRewardPolicyTest {

    private val policy = TaskRewardPolicy()

    private fun sampleTask(
        totalFocusedMinutes: Int = 25,
        deadlineEpochMs: Long? = null,
        completionBonusClaimed: Boolean = false,
        bonusClaimedDate: String? = null,
        status: TaskStatus = TaskStatus.ACTIVE
    ) = TaskItem(
        taskId = 1L,
        title = "Ôn tập giải thuật",
        tag = null,
        priority = TaskPriority.MEDIUM,
        deadlineEpochMs = deadlineEpochMs,
        status = status,
        totalFocusedMinutes = totalFocusedMinutes,
        completionBonusClaimed = completionBonusClaimed,
        bonusClaimedDate = bonusClaimedDate,
        createdTimeEpochMs = 1_000_000L,
        completedTimeEpochMs = null
    )

    @Test
    fun eligibleTaskWithNoDeadlineUnderCapAwards20Coins() {
        for (claimedToday in 0 until EconomyConfig.TASK_DAILY_BONUS_CAP) {
            val result = policy.evaluateCompletionBonus(
                task = sampleTask(totalFocusedMinutes = 25, deadlineEpochMs = null),
                completedAtEpochMs = 2_000_000L,
                dailyBonusClaimedCount = claimedToday
            )
            assertTrue("Expected eligible at count $claimedToday", result.isEligibleForBonus)
            assertEquals(EconomyConfig.TASK_COMPLETION_BONUS_COINS, result.coinsToAward)
            assertEquals(TaskBonusIneligibilityReason.NONE_ELIGIBLE, result.reason)
        }
    }

    @Test
    fun insufficientFocusMinutesBelow25AwardsZeroCoins() {
        listOf(0, 1, 24).forEach { minutes ->
            val result = policy.evaluateCompletionBonus(
                task = sampleTask(totalFocusedMinutes = minutes),
                completedAtEpochMs = 2_000_000L,
                dailyBonusClaimedCount = 0
            )
            assertFalse(result.isEligibleForBonus)
            assertEquals(0, result.coinsToAward)
            assertEquals(TaskBonusIneligibilityReason.INSUFFICIENT_FOCUS, result.reason)
        }
    }

    @Test
    fun exactDeadlineBoundaryIsOnTimeAndPlus1MsIsOverdue() {
        val deadline = 5_000_000L
        val task = sampleTask(totalFocusedMinutes = 30, deadlineEpochMs = deadline)

        assertFalse(task.isOverdueAt(deadline))
        val onBoundary = policy.evaluateCompletionBonus(
            task = task,
            completedAtEpochMs = deadline,
            dailyBonusClaimedCount = 0
        )
        assertTrue(onBoundary.isEligibleForBonus)
        assertEquals(EconomyConfig.TASK_COMPLETION_BONUS_COINS, onBoundary.coinsToAward)
        assertEquals(TaskBonusIneligibilityReason.NONE_ELIGIBLE, onBoundary.reason)

        assertTrue(task.isOverdueAt(deadline + 1L))
        val oneMsPast = policy.evaluateCompletionBonus(
            task = task,
            completedAtEpochMs = deadline + 1L,
            dailyBonusClaimedCount = 0
        )
        assertFalse(oneMsPast.isEligibleForBonus)
        assertEquals(0, oneMsPast.coinsToAward)
        assertEquals(TaskBonusIneligibilityReason.OVERDUE, oneMsPast.reason)
    }

    @Test
    fun dailyCapReachedBlocksFourthTaskOnSameDay() {
        val result = policy.evaluateCompletionBonus(
            task = sampleTask(totalFocusedMinutes = 40),
            completedAtEpochMs = 2_000_000L,
            dailyBonusClaimedCount = EconomyConfig.TASK_DAILY_BONUS_CAP
        )
        assertFalse(result.isEligibleForBonus)
        assertEquals(0, result.coinsToAward)
        assertEquals(TaskBonusIneligibilityReason.DAILY_CAP_REACHED, result.reason)
    }

    @Test
    fun reopenedPreviouslyClaimedTaskCannotClaimAgain() {
        val result = policy.evaluateCompletionBonus(
            task = sampleTask(
                totalFocusedMinutes = 50,
                completionBonusClaimed = true,
                bonusClaimedDate = "2026-12-15",
                status = TaskStatus.ACTIVE
            ),
            completedAtEpochMs = 2_000_000L,
            dailyBonusClaimedCount = 0
        )
        assertFalse(result.isEligibleForBonus)
        assertEquals(0, result.coinsToAward)
        assertEquals(TaskBonusIneligibilityReason.ALREADY_CLAIMED, result.reason)
    }

    @Test
    fun localMidnightRolloverResetsLocalDateInNonUtcTimeZone() {
        val resolver = KotlinxLocalDateResolver(TimeZone.of("Asia/Ho_Chi_Minh"))
        val endOfDay = resolver.endOfLocalDayEpochMs(2026, 12, 16)
        val nextMidnight = endOfDay + 1L

        assertEquals("2026-12-16", resolver.toLocalDateString(endOfDay))
        assertEquals("2026-12-17", resolver.toLocalDateString(nextMidnight))

        val day1Blocked = policy.evaluateCompletionBonus(
            task = sampleTask(totalFocusedMinutes = 25, deadlineEpochMs = nextMidnight + 60_000L),
            completedAtEpochMs = endOfDay,
            dailyBonusClaimedCount = EconomyConfig.TASK_DAILY_BONUS_CAP
        )
        assertFalse(day1Blocked.isEligibleForBonus)
        assertEquals(TaskBonusIneligibilityReason.DAILY_CAP_REACHED, day1Blocked.reason)

        val day2Eligible = policy.evaluateCompletionBonus(
            task = sampleTask(totalFocusedMinutes = 25, deadlineEpochMs = nextMidnight + 60_000L),
            completedAtEpochMs = nextMidnight,
            dailyBonusClaimedCount = 0
        )
        assertTrue(day2Eligible.isEligibleForBonus)
        assertEquals(EconomyConfig.TASK_COMPLETION_BONUS_COINS, day2Eligible.coinsToAward)
    }

    @Test
    fun atLocalTimeEpochMsRespectsMinuteBoundary() {
        val resolver = KotlinxLocalDateResolver(TimeZone.of("Asia/Ho_Chi_Minh"))
        val deadline = resolver.atLocalTimeEpochMs(2026, 12, 16, 14, 30)
        val task = sampleTask(totalFocusedMinutes = 25, deadlineEpochMs = deadline)

        assertEquals("2026-12-16", resolver.toLocalDateString(deadline))
        assertTrue(
            policy.evaluateCompletionBonus(task, deadline, dailyBonusClaimedCount = 0).isEligibleForBonus
        )
        assertEquals(
            TaskBonusIneligibilityReason.OVERDUE,
            policy.evaluateCompletionBonus(task, deadline + 1L, dailyBonusClaimedCount = 0).reason
        )
    }
}
