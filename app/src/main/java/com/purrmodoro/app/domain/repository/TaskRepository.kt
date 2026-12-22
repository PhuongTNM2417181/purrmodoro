package com.purrmodoro.app.domain.repository

import com.purrmodoro.app.domain.model.ActiveTimerLinkState
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskCompletionResult
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskValidationError
import kotlinx.coroutines.flow.Flow

sealed interface TaskMutationResult {
    data class Success(val taskId: Long) : TaskMutationResult
    data class BlockedByActiveTimer(val linkedTaskId: Long) : TaskMutationResult
    data class ValidationFailed(val error: TaskValidationError) : TaskMutationResult
    data object NotFound : TaskMutationResult
}

sealed interface TagMutationResult {
    data class Success(val tagId: Long) : TagMutationResult
    data class ValidationFailed(val error: TaskValidationError) : TagMutationResult
    data object NotFound : TagMutationResult
}

data class BatchDeleteResult(
    val deletedCount: Int,
    val skippedActiveTaskId: Long?
)

class TaskBlockedByActiveTimerException(
    val linkedTaskId: Long
) : IllegalStateException("Task $linkedTaskId is locked by an active Focus session.")

class TaskNotFoundException(
    val taskId: Long
) : NoSuchElementException("Task $taskId was not found.")

interface TaskRepository {
    // Reactive streams
    fun observeTasksWithTags(): Flow<List<TaskItem>>
    fun observeTags(): Flow<List<Tag>>
    fun observeTaskById(taskId: Long): Flow<TaskItem?>
    fun observeDailyBonusCount(localDate: String): Flow<Int>
    fun observeActiveTimerLink(): Flow<ActiveTimerLinkState>

    // Task CRUD (guarded by active timer lock on delete/complete)
    suspend fun createTask(
        title: String,
        tagId: Long?,
        priority: TaskPriority,
        deadlineEpochMs: Long?
    ): TaskMutationResult

    suspend fun updateTask(
        taskId: Long,
        title: String,
        tagId: Long?,
        priority: TaskPriority,
        deadlineEpochMs: Long?
    ): TaskMutationResult

    suspend fun deleteTask(taskId: Long): TaskMutationResult
    suspend fun updateTasksTag(taskIds: Set<Long>, tagId: Long?): Int
    suspend fun deleteTasksBatch(taskIds: Set<Long>): BatchDeleteResult

    // Anti-farm completion toggle & Focus accumulation
    suspend fun toggleTaskCompletion(taskId: Long): Result<TaskCompletionResult>
    suspend fun recordCompletedFocusMinutes(taskId: Long, addedMinutes: Int)

    // Tag CRUD
    suspend fun createTag(name: String, customColorHex: String): TagMutationResult
    suspend fun updateTag(tagId: Long, name: String, customColorHex: String): TagMutationResult
    suspend fun deleteTag(tagId: Long): TagMutationResult
}
