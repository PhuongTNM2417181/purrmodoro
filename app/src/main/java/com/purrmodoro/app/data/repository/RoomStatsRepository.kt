package com.purrmodoro.app.data.repository

import com.purrmodoro.app.data.local.dao.FocusSessionDao
import com.purrmodoro.app.data.local.dao.TaskDao
import com.purrmodoro.app.data.local.entity.FocusSessionEntity
import com.purrmodoro.app.domain.model.FocusSessionRecord
import com.purrmodoro.app.domain.repository.StatsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomStatsRepository(
    private val focusSessionDao: FocusSessionDao,
    private val taskDao: TaskDao
) : StatsRepository {

    override fun observeCompletedFocusSessions(): Flow<List<FocusSessionRecord>> {
        return focusSessionDao.observeCompletedFocusSessions().map { entities ->
            entities.map { it.toRecord() }
        }
    }

    override fun observeTaskTitles(): Flow<Map<Long, String>> {
        return taskDao.observeAll().map { tasks ->
            tasks.associate { it.taskId to it.title }
        }
    }

    private fun FocusSessionEntity.toRecord(): FocusSessionRecord = FocusSessionRecord(
        sessionId = sessionId,
        taskId = taskId,
        mode = mode,
        outcomeStatus = outcomeStatus,
        actualDurationSec = actualDuration,
        startTimeEpochMs = startTime,
        endTimeEpochMs = endTime,
        localDate = localDate,
        fishCoinsEarned = fishCoinsEarned,
        taskTitleSnapshot = taskTitleSnapshot
    )
}
