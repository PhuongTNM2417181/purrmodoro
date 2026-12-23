package com.purrmodoro.app.feature.pomodoro.data

import androidx.room.withTransaction
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.data.local.entity.FocusSessionEntity
import com.purrmodoro.app.data.local.entity.OwnedCatEntity
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatHealthStatus
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import com.purrmodoro.app.feature.pomodoro.domain.CompletedFocusSettlementResult
import com.purrmodoro.app.feature.pomodoro.domain.FocusSessionRecord
import com.purrmodoro.app.feature.pomodoro.domain.FocusTaskSummary
import com.purrmodoro.app.feature.pomodoro.domain.PomodoroRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Room-backed [PomodoroRepository] for task summary observation and atomic FocusSession settlement.
 */
class RoomPomodoroRepository(
    private val database: PurrmodoroDatabase
) : PomodoroRepository {

    private val taskDao = database.taskDao()
    private val tagDao = database.tagDao()
    private val focusSessionDao = database.focusSessionDao()
    private val ownedCatDao = database.ownedCatDao()
    private val walletDao = database.walletDao()

    override fun observeTaskSummary(taskId: Long): Flow<FocusTaskSummary?> {
        return combine(
            taskDao.observeById(taskId),
            tagDao.observeAll()
        ) { task, tags ->
            if (task == null) {
                null
            } else {
                val tag = task.tagId?.let { tagId -> tags.firstOrNull { it.tagId == tagId } }
                FocusTaskSummary(
                    taskId = task.taskId,
                    title = task.title,
                    totalFocusedMinutes = task.totalFocusedMinutes,
                    tagName = tag?.tagName,
                    tagColorHex = tag?.customColor
                )
            }
        }
    }

    override suspend fun getTaskSummary(taskId: Long): FocusTaskSummary? {
        val task = taskDao.getById(taskId) ?: return null
        val tag = task.tagId?.let { tagDao.getById(it) }
        return FocusTaskSummary(
            taskId = task.taskId,
            title = task.title,
            totalFocusedMinutes = task.totalFocusedMinutes,
            tagName = tag?.tagName,
            tagColorHex = tag?.customColor
        )
    }

    override suspend fun recordSession(record: FocusSessionRecord): Long {
        return focusSessionDao.insert(record.toEntity())
    }

    override suspend fun hasCompletedSessionForStartTime(
        mode: SessionMode,
        startTimeEpochMs: Long
    ): Boolean {
        return focusSessionDao.hasCompletedSessionForStartTime(mode.name, startTimeEpochMs)
    }

    override suspend fun addTaskFocusedMinutes(taskId: Long, minutes: Int) {
        if (minutes > 0) {
            taskDao.addFocusedMinutes(taskId, minutes)
        }
    }

    override suspend fun getCompletedFocusDates(): List<String> {
        return focusSessionDao.observeCompletedFocusSessions().first().map { it.localDate }
    }

    override suspend fun settleCompletedFocusSession(
        record: FocusSessionRecord,
        unlockCatId: Int?,
        unlockedTimeEpochMs: Long,
        coinsToCredit: Int,
        linkedTaskId: Long?,
        focusedMinutesToAdd: Int
    ): CompletedFocusSettlementResult {
        return database.withTransaction {
            if (focusSessionDao.hasCompletedSessionForStartTime(record.mode.name, record.startTimeEpochMs)) {
                return@withTransaction CompletedFocusSettlementResult(
                    alreadySettled = true,
                    unlockedNewCat = false
                )
            }

            focusSessionDao.insert(record.toEntity())

            val unlockedNewCat = if (unlockCatId != null && CatCatalog.getById(unlockCatId) != null) {
                val insertedId = ownedCatDao.insertIfAbsent(
                    OwnedCatEntity(
                        catId = unlockCatId,
                        healthStatus = CatHealthStatus.HEALTHY.name,
                        healthPoint = EconomyConfig.MAX_CAT_HP,
                        unlockedTime = unlockedTimeEpochMs
                    )
                )
                insertedId != -1L
            } else {
                false
            }

            if (coinsToCredit > 0) {
                walletDao.addCoins(coinsToCredit)
            }

            if (linkedTaskId != null && focusedMinutesToAdd > 0) {
                taskDao.addFocusedMinutes(linkedTaskId, focusedMinutesToAdd)
            }

            CompletedFocusSettlementResult(
                alreadySettled = false,
                unlockedNewCat = unlockedNewCat
            )
        }
    }

    override suspend fun settleCompletedBreakSession(record: FocusSessionRecord): Boolean {
        return database.withTransaction {
            if (focusSessionDao.hasCompletedSessionForStartTime(record.mode.name, record.startTimeEpochMs)) {
                return@withTransaction false
            }
            focusSessionDao.insert(record.toEntity())
            true
        }
    }

    private fun FocusSessionRecord.toEntity(): FocusSessionEntity = FocusSessionEntity(
        taskId = taskId,
        itemId = itemId,
        catId = catId,
        mode = mode.name,
        outcomeStatus = outcomeStatus.name,
        plannedDuration = plannedDurationSec,
        actualDuration = actualDurationSec,
        startTime = startTimeEpochMs,
        endTime = endTimeEpochMs,
        localDate = localDate,
        fishCoinsEarned = fishCoinsEarned,
        taskTitleSnapshot = taskTitleSnapshot
    )
}
