package com.purrmodoro.app.feature.pomodoro.data

import com.purrmodoro.app.data.local.dao.FocusSessionDao
import com.purrmodoro.app.data.local.dao.TagDao
import com.purrmodoro.app.data.local.dao.TaskDao
import com.purrmodoro.app.data.local.entity.FocusSessionEntity
import com.purrmodoro.app.feature.pomodoro.domain.FocusSessionRecord
import com.purrmodoro.app.feature.pomodoro.domain.FocusTaskSummary
import com.purrmodoro.app.feature.pomodoro.domain.PomodoroRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Room-backed [PomodoroRepository] for task summary observation and FocusSession persistence.
 */
class RoomPomodoroRepository(
    private val taskDao: TaskDao,
    private val tagDao: TagDao,
    private val focusSessionDao: FocusSessionDao
) : PomodoroRepository {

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
        return focusSessionDao.insert(
            FocusSessionEntity(
                taskId = record.taskId,
                itemId = record.itemId,
                catId = record.catId,
                mode = record.mode.name,
                outcomeStatus = record.outcomeStatus.name,
                plannedDuration = record.plannedDurationSec,
                actualDuration = record.actualDurationSec,
                startTime = record.startTimeEpochMs,
                endTime = record.endTimeEpochMs,
                localDate = record.localDate,
                fishCoinsEarned = record.fishCoinsEarned
            )
        )
    }

    override suspend fun hasCompletedSessionForStartTime(
        mode: com.purrmodoro.app.domain.model.SessionMode,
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
}
