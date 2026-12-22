package com.purrmodoro.app.feature.pomodoro.domain

import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.domain.model.SessionOutcomeStatus
import kotlinx.coroutines.flow.Flow

data class FocusTaskSummary(
    val taskId: Long,
    val title: String,
    val totalFocusedMinutes: Int,
    val tagName: String? = null,
    val tagColorHex: String? = null
)

data class FocusSessionRecord(
    val taskId: Long?,
    val itemId: Long?,
    val catId: Int?,
    val mode: SessionMode,
    val outcomeStatus: SessionOutcomeStatus,
    val plannedDurationSec: Int,
    val actualDurationSec: Int,
    val startTimeEpochMs: Long,
    val endTimeEpochMs: Long,
    val localDate: String,
    val fishCoinsEarned: Int,
    val taskTitleSnapshot: String? = null
)

data class CompletedFocusSettlementResult(
    val alreadySettled: Boolean,
    val unlockedNewCat: Boolean
)

/**
 * Pure-Kotlin repository contract for FocusSession task lookup and session recording.
 */
interface PomodoroRepository {
    fun observeTaskSummary(taskId: Long): Flow<FocusTaskSummary?>
    suspend fun getTaskSummary(taskId: Long): FocusTaskSummary?
    suspend fun recordSession(record: FocusSessionRecord): Long
    suspend fun hasCompletedSessionForStartTime(mode: SessionMode, startTimeEpochMs: Long): Boolean
    suspend fun addTaskFocusedMinutes(taskId: Long, minutes: Int)
    suspend fun getCompletedFocusDates(): List<String>

    suspend fun settleCompletedFocusSession(
        record: FocusSessionRecord,
        unlockCatId: Int?,
        unlockedTimeEpochMs: Long,
        coinsToCredit: Int,
        linkedTaskId: Long?,
        focusedMinutesToAdd: Int
    ): CompletedFocusSettlementResult

    suspend fun settleCompletedBreakSession(record: FocusSessionRecord): Boolean
}
