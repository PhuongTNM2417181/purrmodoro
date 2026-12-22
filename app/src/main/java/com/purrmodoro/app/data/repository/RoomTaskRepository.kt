package com.purrmodoro.app.data.repository

import androidx.room.withTransaction
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.data.local.PurrmodoroDatabase
import com.purrmodoro.app.data.local.datastore.TaskBonusQuotaPrefs
import com.purrmodoro.app.data.local.datastore.UserPrefsDataStore
import com.purrmodoro.app.data.local.entity.TagEntity
import com.purrmodoro.app.data.local.entity.TaskEntity
import com.purrmodoro.app.domain.model.ActiveTimerLinkState
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskCompletionResult
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.domain.model.TaskValidationException
import com.purrmodoro.app.domain.repository.BatchDeleteResult
import com.purrmodoro.app.domain.repository.TagMutationResult
import com.purrmodoro.app.domain.repository.TaskBlockedByActiveTimerException
import com.purrmodoro.app.domain.repository.TaskMutationResult
import com.purrmodoro.app.domain.repository.TaskNotFoundException
import com.purrmodoro.app.domain.repository.TaskRepository
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.domain.tasks.TaskRewardPolicy
import com.purrmodoro.app.domain.tasks.TaskValidator
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class RoomTaskRepository(
    private val database: PurrmodoroDatabase,
    private val userPrefsDataStore: UserPrefsDataStore,
    private val clockProvider: ClockProvider,
    private val localDateResolver: LocalDateResolver,
    private val taskValidator: TaskValidator,
    private val taskRewardPolicy: TaskRewardPolicy
) : TaskRepository {

    private val taskDao = database.taskDao()
    private val tagDao = database.tagDao()
    private val walletDao = database.walletDao()
    private val focusSessionDao = database.focusSessionDao()
    private val taskQuotaMutex = Mutex()

    override fun observeTasksWithTags(): Flow<List<TaskItem>> {
        return combine(taskDao.observeAll(), tagDao.observeAll()) { tasks, tags ->
            val tagsById = tags.associate { it.tagId to it.toDomain() }
            tasks.map { entity -> entity.toDomain(entity.tagId?.let(tagsById::get)) }
        }
    }

    override fun observeTags(): Flow<List<Tag>> {
        return tagDao.observeAll().map { tags ->
            tags.map { it.toDomain() }.sortedBy { it.name.lowercase() }
        }
    }

    override fun observeTaskById(taskId: Long): Flow<TaskItem?> {
        return combine(taskDao.observeById(taskId), tagDao.observeAll()) { task, tags ->
            val entity = task ?: return@combine null
            val tag = entity.tagId?.let { id -> tags.firstOrNull { it.tagId == id }?.toDomain() }
            entity.toDomain(tag)
        }
    }

    override fun observeDailyBonusCount(localDate: String): Flow<Int> {
        return combine(
            taskDao.observeDailyBonusCount(localDate),
            userPrefsDataStore.taskBonusQuota
        ) { dbCount, quotaPrefs ->
            effectiveDailyBonusCount(localDate, dbCount, quotaPrefs)
        }
    }

    override fun observeActiveTimerLink(): Flow<ActiveTimerLinkState> {
        return userPrefsDataStore.timerState.map { state ->
            ActiveTimerLinkState(
                isTimerActive = state.timerStatus == "RUNNING" || state.timerStatus == "PAUSED",
                linkedTaskId = state.linkedTaskId
            )
        }
    }

    override suspend fun createTask(
        title: String,
        tagId: Long?,
        priority: TaskPriority,
        deadlineEpochMs: Long?
    ): TaskMutationResult {
        val validTitle = taskValidator.validateTitle(title).getOrElse { throwable ->
            val error = (throwable as? TaskValidationException)?.error ?: throw throwable
            return TaskMutationResult.ValidationFailed(error)
        }
        val now = clockProvider.nowEpochMs()
        val validDeadline = taskValidator.validateDeadlineOnSave(
            newDeadlineEpochMs = deadlineEpochMs,
            previousDeadlineEpochMs = null,
            nowEpochMs = now
        ).getOrElse { throwable ->
            val error = (throwable as? TaskValidationException)?.error ?: throw throwable
            return TaskMutationResult.ValidationFailed(error)
        }

        val insertedId = database.withTransaction {
            val resolvedTagId = tagId?.takeIf { tagDao.getById(it) != null }
            taskDao.insert(
                TaskEntity(
                    tagId = resolvedTagId,
                    title = validTitle,
                    priority = priority.name,
                    deadline = validDeadline,
                    status = TaskStatus.ACTIVE.name,
                    totalFocusedMinutes = 0,
                    completionBonusClaimedStatus = false,
                    bonusClaimedDate = null,
                    createdTime = now,
                    completedTime = null
                )
            )
        }
        return TaskMutationResult.Success(insertedId)
    }

    override suspend fun updateTask(
        taskId: Long,
        title: String,
        tagId: Long?,
        priority: TaskPriority,
        deadlineEpochMs: Long?
    ): TaskMutationResult {
        val validTitle = taskValidator.validateTitle(title).getOrElse { throwable ->
            val error = (throwable as? TaskValidationException)?.error ?: throw throwable
            return TaskMutationResult.ValidationFailed(error)
        }

        return database.withTransaction {
            val existing = taskDao.getById(taskId)
                ?: return@withTransaction TaskMutationResult.NotFound
            val now = clockProvider.nowEpochMs()
            val validDeadline = taskValidator.validateDeadlineOnSave(
                newDeadlineEpochMs = deadlineEpochMs,
                previousDeadlineEpochMs = existing.deadline,
                nowEpochMs = now
            ).getOrElse { throwable ->
                val error = (throwable as? TaskValidationException)?.error ?: throw throwable
                return@withTransaction TaskMutationResult.ValidationFailed(error)
            }

            val resolvedTagId = tagId?.takeIf { tagDao.getById(it) != null }
            taskDao.update(
                existing.copy(
                    title = validTitle,
                    tagId = resolvedTagId,
                    priority = priority.name,
                    deadline = validDeadline
                )
            )
            TaskMutationResult.Success(taskId)
        }
    }

    override suspend fun deleteTask(taskId: Long): TaskMutationResult {
        return taskQuotaMutex.withLock {
            if (isLockedByActiveTimer(taskId)) {
                return@withLock TaskMutationResult.BlockedByActiveTimer(taskId)
            }
            val now = clockProvider.nowEpochMs()
            val today = localDateResolver.toLocalDateString(now)
            val quotaPrefs = userPrefsDataStore.taskBonusQuota.first()
            var preDeleteSyncCount: Int? = null
            val result = database.withTransaction {
                val existing = taskDao.getById(taskId)
                    ?: return@withTransaction TaskMutationResult.NotFound
                if (existing.completionBonusClaimedStatus && existing.bonusClaimedDate == today) {
                    preDeleteSyncCount = effectiveDailyBonusCount(
                        localDate = today,
                        dbCount = taskDao.getDailyBonusCount(today),
                        quotaPrefs = quotaPrefs
                    )
                }
                TaskMutationResult.Success(existing.taskId)
            }
            preDeleteSyncCount?.let { count ->
                withContext(NonCancellable) {
                    userPrefsDataStore.recordTaskBonusClaimed(today, count)
                }
            }
            if (result !is TaskMutationResult.Success) {
                return@withLock result
            }
            database.withTransaction {
                val existing = taskDao.getById(taskId)
                    ?: return@withTransaction TaskMutationResult.NotFound
                focusSessionDao.updateTaskTitleSnapshot(existing.taskId, existing.title)
                taskDao.deleteById(existing.taskId)
                TaskMutationResult.Success(taskId)
            }
        }
    }

    override suspend fun updateTasksTag(taskIds: Set<Long>, tagId: Long?): Int {
        if (taskIds.isEmpty()) return 0
        return database.withTransaction {
            val resolvedTagId = tagId?.takeIf { tagDao.getById(it) != null }
            val ids = taskIds.toList()
            val existingCount = taskDao.getByIds(ids).size
            if (existingCount > 0) {
                taskDao.updateTagForTasks(ids, resolvedTagId)
            }
            existingCount
        }
    }

    override suspend fun deleteTasksBatch(taskIds: Set<Long>): BatchDeleteResult {
        if (taskIds.isEmpty()) return BatchDeleteResult(deletedCount = 0, skippedActiveTaskId = null)
        return taskQuotaMutex.withLock {
            val activeLink = observeActiveTimerLink().first()
            val skippedActiveTaskId = if (activeLink.isTimerActive && activeLink.linkedTaskId in taskIds) {
                activeLink.linkedTaskId
            } else {
                null
            }
            val deletableIds = taskIds.filterNot { it == skippedActiveTaskId }
            if (deletableIds.isEmpty()) {
                return@withLock BatchDeleteResult(deletedCount = 0, skippedActiveTaskId = skippedActiveTaskId)
            }

            val now = clockProvider.nowEpochMs()
            val today = localDateResolver.toLocalDateString(now)
            val quotaPrefs = userPrefsDataStore.taskBonusQuota.first()
            var preDeleteSyncCount: Int? = null
            database.withTransaction {
                val existingTasks = taskDao.getByIds(deletableIds)
                if (existingTasks.any { it.completionBonusClaimedStatus && it.bonusClaimedDate == today }) {
                    preDeleteSyncCount = effectiveDailyBonusCount(
                        localDate = today,
                        dbCount = taskDao.getDailyBonusCount(today),
                        quotaPrefs = quotaPrefs
                    )
                }
            }
            preDeleteSyncCount?.let { count ->
                withContext(NonCancellable) {
                    userPrefsDataStore.recordTaskBonusClaimed(today, count)
                }
            }

            val deletedCount = database.withTransaction {
                val existingTasks = taskDao.getByIds(deletableIds)
                if (existingTasks.isEmpty()) return@withTransaction 0
                existingTasks.forEach { task ->
                    focusSessionDao.updateTaskTitleSnapshot(task.taskId, task.title)
                }
                val idsToDelete = existingTasks.map { it.taskId }
                taskDao.deleteByIds(idsToDelete)
                idsToDelete.size
            }
            BatchDeleteResult(deletedCount = deletedCount, skippedActiveTaskId = skippedActiveTaskId)
        }
    }

    override suspend fun toggleTaskCompletion(taskId: Long): Result<TaskCompletionResult> {
        return taskQuotaMutex.withLock {
            if (isLockedByActiveTimer(taskId)) {
                return@withLock Result.failure(TaskBlockedByActiveTimerException(taskId))
            }

            val now = clockProvider.nowEpochMs()
            val quotaPrefs = userPrefsDataStore.taskBonusQuota.first()

            var bonusQuotaUpdate: Pair<String, Int>? = null
            val txResult = database.withTransaction {
                val existing = taskDao.getById(taskId)
                    ?: return@withTransaction Result.failure(TaskNotFoundException(taskId))
                val tag = existing.tagId?.let { tagDao.getById(it)?.toDomain() }
                val currentTask = existing.toDomain(tag)
                val completedAt = maxOf(now, existing.createdTime)
                val today = localDateResolver.toLocalDateString(completedAt)
                val dbCount = taskDao.getDailyBonusCount(today)
                val effectiveCount = effectiveDailyBonusCount(today, dbCount, quotaPrefs)

                if (currentTask.status == TaskStatus.COMPLETED) {
                    val reopened = existing.copy(
                        status = TaskStatus.ACTIVE.name,
                        completedTime = null
                    )
                    taskDao.update(reopened)
                    return@withTransaction Result.success(
                        TaskCompletionResult(
                            task = reopened.toDomain(tag),
                            coinsAwarded = 0,
                            ineligibilityReason = null,
                            updatedDailyBonusCount = effectiveCount
                        )
                    )
                }

                val evaluation = taskRewardPolicy.evaluateCompletionBonus(
                    task = currentTask,
                    completedAtEpochMs = completedAt,
                    dailyBonusClaimedCount = effectiveCount
                )

                if (evaluation.isEligibleForBonus) {
                    val completed = existing.copy(
                        status = TaskStatus.COMPLETED.name,
                        completedTime = completedAt,
                        completionBonusClaimedStatus = true,
                        bonusClaimedDate = today
                    )
                    taskDao.update(completed)
                    walletDao.addCoins(evaluation.coinsToAward)
                    val newDailyCount = (effectiveCount + 1).coerceAtMost(EconomyConfig.TASK_DAILY_BONUS_CAP)
                    bonusQuotaUpdate = today to newDailyCount
                    Result.success(
                        TaskCompletionResult(
                            task = completed.toDomain(tag),
                            coinsAwarded = evaluation.coinsToAward,
                            ineligibilityReason = null,
                            updatedDailyBonusCount = newDailyCount
                        )
                    )
                } else {
                    val completed = existing.copy(
                        status = TaskStatus.COMPLETED.name,
                        completedTime = completedAt
                    )
                    taskDao.update(completed)
                    Result.success(
                        TaskCompletionResult(
                            task = completed.toDomain(tag),
                            coinsAwarded = 0,
                            ineligibilityReason = evaluation.reason,
                            updatedDailyBonusCount = effectiveCount
                        )
                    )
                }
            }

            bonusQuotaUpdate?.let { (localDate, newCount) ->
                withContext(NonCancellable) {
                    userPrefsDataStore.recordTaskBonusClaimed(localDate, newCount)
                }
            }
            txResult
        }
    }

    override suspend fun recordCompletedFocusMinutes(taskId: Long, addedMinutes: Int) {
        if (addedMinutes <= 0) return
        database.withTransaction {
            taskDao.addFocusedMinutes(taskId, addedMinutes)
        }
    }

    override suspend fun createTag(name: String, customColorHex: String): TagMutationResult {
        return database.withTransaction {
            val existingTags = tagDao.getAll().map { it.toDomain() }
            val (validName, validHex) = taskValidator.validateTagInput(
                rawName = name,
                rawColorHex = customColorHex,
                existingTags = existingTags,
                editingTagId = null
            ).getOrElse { throwable ->
                val error = (throwable as? TaskValidationException)?.error ?: throw throwable
                return@withTransaction TagMutationResult.ValidationFailed(error)
            }

            val insertedId = tagDao.insert(
                TagEntity(
                    tagName = validName,
                    customColor = validHex
                )
            )
            TagMutationResult.Success(insertedId)
        }
    }

    override suspend fun updateTag(
        tagId: Long,
        name: String,
        customColorHex: String
    ): TagMutationResult {
        return database.withTransaction {
            val existing = tagDao.getById(tagId)
                ?: return@withTransaction TagMutationResult.NotFound
            val existingTags = tagDao.getAll().map { it.toDomain() }
            val (validName, validHex) = taskValidator.validateTagInput(
                rawName = name,
                rawColorHex = customColorHex,
                existingTags = existingTags,
                editingTagId = tagId
            ).getOrElse { throwable ->
                val error = (throwable as? TaskValidationException)?.error ?: throw throwable
                return@withTransaction TagMutationResult.ValidationFailed(error)
            }

            tagDao.update(
                existing.copy(
                    tagName = validName,
                    customColor = validHex
                )
            )
            TagMutationResult.Success(tagId)
        }
    }

    override suspend fun deleteTag(tagId: Long): TagMutationResult {
        return database.withTransaction {
            val existing = tagDao.getById(tagId)
                ?: return@withTransaction TagMutationResult.NotFound
            tagDao.delete(existing)
            TagMutationResult.Success(tagId)
        }
    }

    private suspend fun isLockedByActiveTimer(taskId: Long): Boolean {
        val link = observeActiveTimerLink().first()
        return link.isTimerActive && link.linkedTaskId == taskId
    }

    private fun effectiveDailyBonusCount(
        localDate: String,
        dbCount: Int,
        quotaPrefs: TaskBonusQuotaPrefs
    ): Int {
        val prefsCount = if (quotaPrefs.date == localDate) quotaPrefs.count else 0
        return maxOf(dbCount, prefsCount).coerceAtMost(EconomyConfig.TASK_DAILY_BONUS_CAP)
    }

    private fun TagEntity.toDomain(): Tag = Tag(
        tagId = tagId,
        name = tagName,
        customColorHex = customColor
    )

    private fun TaskEntity.toDomain(tag: Tag?): TaskItem = TaskItem(
        taskId = taskId,
        title = title,
        tag = tag,
        priority = runCatching { TaskPriority.valueOf(priority) }.getOrDefault(TaskPriority.MEDIUM),
        deadlineEpochMs = deadline,
        status = runCatching { TaskStatus.valueOf(status) }.getOrDefault(TaskStatus.ACTIVE),
        totalFocusedMinutes = totalFocusedMinutes,
        completionBonusClaimed = completionBonusClaimedStatus,
        bonusClaimedDate = bonusClaimedDate,
        createdTimeEpochMs = createdTime,
        completedTimeEpochMs = completedTime
    )
}
