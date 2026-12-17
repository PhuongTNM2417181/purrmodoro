# Domain, Repository & UI Contracts (`004-task-management`)

**Feature**: [`spec.md`](./../spec.md) | **Plan**: [`plan.md`](./../plan.md) | **Date**: 2026-12-16

These contracts define the pure-Kotlin domain engines, the shared `TaskRepository` interface (consumed by `feature/tasks/` and `002-pomodoro-timer`), and the internal `feature/tasks/` UDF UI contract.

---

## 1. Shared Economy Constants Referenced (`domain/model/EconomyConfig.kt`)

`004-task-management` consumes the centralized constants owned by `EconomyConfig.kt` (no duplicate magic numbers in `feature/tasks/`):

- `EconomyConfig.TASK_COMPLETION_BONUS_COINS = 20`
- `EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES = 25`
- `EconomyConfig.TASK_DAILY_BONUS_CAP = 3`

---

## 2. Domain Models (`domain/model/TaskModels.kt`)

```kotlin
package com.purrmodoro.app.domain.model

enum class TaskPriority { HIGH, MEDIUM, LOW }

enum class TaskStatus { ACTIVE, COMPLETED }

enum class TaskFilter { ALL, ACTIVE, COMPLETED }

enum class TaskBonusIneligibilityReason {
    NONE_ELIGIBLE,
    ALREADY_CLAIMED,
    OVERDUE,
    INSUFFICIENT_FOCUS,
    DAILY_CAP_REACHED
}

data class Tag(
    val tagId: Long,
    val name: String,
    val customColorHex: String
)

data class TaskItem(
    val taskId: Long,
    val title: String,
    val tag: Tag?,
    val priority: TaskPriority,
    val deadlineEpochMs: Long?,
    val status: TaskStatus,
    val totalFocusedMinutes: Int,
    val completionBonusClaimed: Boolean,
    val bonusClaimedDate: String?,
    val createdTimeEpochMs: Long,
    val completedTimeEpochMs: Long?
) {
    fun isOverdueAt(nowEpochMs: Long): Boolean =
        status == TaskStatus.ACTIVE && deadlineEpochMs != null && nowEpochMs > deadlineEpochMs
}

data class TaskBonusEvaluation(
    val isEligibleForBonus: Boolean,
    val coinsToAward: Int,
    val reason: TaskBonusIneligibilityReason
)

data class TaskCompletionResult(
    val task: TaskItem,
    val coinsAwarded: Int,
    val ineligibilityReason: TaskBonusIneligibilityReason?,
    val updatedDailyBonusCount: Int
)

data class ActiveTimerLinkState(
    val isTimerActive: Boolean,
    val linkedTaskId: Long?
)

sealed interface TaskValidationError {
    data object BlankTitle : TaskValidationError
    data class TitleTooLong(val max: Int = 120) : TaskValidationError
    data object PastDeadline : TaskValidationError
    data object BlankTagName : TaskValidationError
    data class TagNameTooLong(val max: Int = 30) : TaskValidationError
    data object DuplicateTagName : TaskValidationError
    data object InvalidTagColorHex : TaskValidationError
}

object TagColorPalette {
    val swatches: List<String> = listOf(
        "#C85A32", // Terracotta
        "#5E9A7E", // Sage
        "#E6A119", // Honey
        "#7B61B8", // Lavender
        "#3E7CB1", // Slate Blue
        "#B85D7A", // Berry
        "#6B8E4E", // Olive
        "#7A6A5F"  // Mocha
    )
    const val DEFAULT_HEX = "#C85A32"
}
```

---

## 3. Pure-Kotlin Domain Engines (`domain/tasks/`)

> **KMP/iOS-Ready Rule**: Zero `android.*`, `java.time.*`, or `java.util.Date` imports. All calendar math uses `kotlinx-datetime`.

```kotlin
package com.purrmodoro.app.domain.tasks

import com.purrmodoro.app.domain.model.*

interface LocalDateResolver {
    fun toLocalDateString(epochMs: Long): String
    fun endOfLocalDayEpochMs(year: Int, monthNumber: Int, dayOfMonth: Int): Long
    fun atLocalTimeEpochMs(year: Int, monthNumber: Int, dayOfMonth: Int, hour: Int, minute: Int): Long
}

class TaskRewardPolicy {
    fun evaluateCompletionBonus(
        task: TaskItem,
        completedAtEpochMs: Long,
        dailyBonusClaimedCount: Int
    ): TaskBonusEvaluation
}

class TaskSorter {
    fun filterAndSort(
        tasks: List<TaskItem>,
        statusFilter: TaskFilter,
        selectedTagId: Long?
    ): List<TaskItem>
}

class TaskValidator {
    fun validateTitle(rawTitle: String): Result<String> // trimmed 1..120
    fun validateDeadlineOnSave(
        newDeadlineEpochMs: Long?,
        previousDeadlineEpochMs: Long?,
        nowEpochMs: Long
    ): Result<Long?> // rejects new/changed deadline <= nowEpochMs
    fun validateTagInput(
        rawName: String,
        rawColorHex: String,
        existingTags: List<Tag>,
        editingTagId: Long? = null
    ): Result<Pair<String, String>> // trimmed name + normalized uppercase #RRGGBB/#AARRGGBB
}
```

---

## 4. Shared Repository Contract (`domain/repository/TaskRepository.kt`)

Consumed by `feature/tasks/` (`004`) and `feature/pomodoro/` (`002`):

```kotlin
package com.purrmodoro.app.domain.repository

import com.purrmodoro.app.domain.model.*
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

interface TaskRepository {
    // Reactive streams
    fun observeTasksWithTags(): Flow<List<TaskItem>>
    fun observeTags(): Flow<List<Tag>>
    fun observeTaskById(taskId: Long): Flow<TaskItem?>          // consumed by 002 FocusSession
    fun observeDailyBonusCount(localDate: String): Flow<Int>  // max(dbCount, prefsQuotaCount)
    fun observeActiveTimerLink(): Flow<ActiveTimerLinkState>  // from UserPrefsDataStore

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

    // Anti-farm completion toggle & Focus accumulation
    suspend fun toggleTaskCompletion(taskId: Long): Result<TaskCompletionResult>
    suspend fun recordCompletedFocusMinutes(taskId: Long, addedMinutes: Int) // consumed by 002

    // Tag CRUD
    suspend fun createTag(name: String, customColorHex: String): TagMutationResult
    suspend fun updateTag(tagId: Long, name: String, customColorHex: String): TagMutationResult
    suspend fun deleteTag(tagId: Long): TagMutationResult
}
```

---

## 5. `Tasks` ViewModel & Navigation Contract (`feature/tasks/viewmodel/` & `core/navigation/`)

```kotlin
package com.purrmodoro.app.feature.tasks.viewmodel

import com.purrmodoro.app.domain.model.*

data class TaskCardUiModel(
    val task: TaskItem,
    val isOverdue: Boolean,
    val bonusStatusText: String,
    val isFocusReady: Boolean,
    val isLockedByActiveTimer: Boolean
)

data class TaskEditorDraft(
    val editingTaskId: Long? = null,
    val title: String = "",
    val selectedTagId: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val deadlineEpochMs: Long? = null,
    val originalDeadlineEpochMs: Long? = null,
    val titleError: TaskValidationError? = null,
    val deadlineError: TaskValidationError? = null
)

data class TagEditorDraft(
    val editingTagId: Long? = null,
    val name: String = "",
    val colorHex: String = TagColorPalette.DEFAULT_HEX,
    val error: TaskValidationError? = null
)

data class TasksUiState(
    val tasks: List<TaskCardUiModel> = emptyList(),
    val hasAnyTasksInDatabase: Boolean = false,
    val tags: List<Tag> = emptyList(),
    val selectedStatusFilter: TaskFilter = TaskFilter.ALL,
    val selectedTagId: Long? = null,
    val dailyBonusCount: Int = 0,
    val dailyBonusCap: Int = EconomyConfig.TASK_DAILY_BONUS_CAP,
    val activeTimerLink: ActiveTimerLinkState = ActiveTimerLinkState(false, null),
    val taskEditor: TaskEditorDraft? = null,
    val tagEditor: TagEditorDraft? = null,
    val pendingDeleteTask: TaskItem? = null,
    val pendingDeleteTag: Tag? = null,
    val snackbarMessage: TasksSnackbarMessage? = null
)

sealed interface TasksSnackbarMessage {
    data object BonusAwarded : TasksSnackbarMessage
    data class CompletedWithoutBonus(val reason: TaskBonusIneligibilityReason) : TasksSnackbarMessage
    data object BlockedByActiveTimer : TasksSnackbarMessage
    data object AnotherTimerRunning : TasksSnackbarMessage
}

sealed interface TasksUiEvent {
    data class SelectStatusFilter(val filter: TaskFilter) : TasksUiEvent
    data class SelectTagFilter(val tagId: Long?) : TasksUiEvent
    data class ToggleTaskCompletion(val taskId: Long) : TasksUiEvent
    data class RequestFocusTask(val taskId: Long) : TasksUiEvent
    data object OpenCreateTaskModal : TasksUiEvent
    data class OpenEditTaskModal(val task: TaskItem) : TasksUiEvent
    data object DismissTaskModal : TasksUiEvent
    data class UpdateTaskDraft(val title: String? = null, val tagId: Long? = null, val clearTag: Boolean = false, val priority: TaskPriority? = null, val deadlineEpochMs: Long? = null, val clearDeadline: Boolean = false) : TasksUiEvent
    data object SaveTaskDraft : TasksUiEvent
    data class RequestDeleteTask(val task: TaskItem) : TasksUiEvent
    data object ConfirmDeleteTask : TasksUiEvent
    data object DismissDeleteTask : TasksUiEvent
    data object OpenCreateTagEditor : TasksUiEvent
    data class OpenEditTagEditor(val tag: Tag) : TasksUiEvent
    data object DismissTagEditor : TasksUiEvent
    data class UpdateTagDraft(val name: String? = null, val colorHex: String? = null) : TasksUiEvent
    data object SaveTagDraft : TasksUiEvent
    data class RequestDeleteTag(val tag: Tag) : TasksUiEvent
    data object ConfirmDeleteTag : TasksUiEvent
    data object DismissDeleteTag : TasksUiEvent
    data object RefreshClock : TasksUiEvent
    data object DismissSnackbar : TasksUiEvent
}
```

> **Navigation Hook (`core/navigation/NavGraph.kt`)**: Update `tasksContent` to accept `onFocusTask: (Long) -> Unit` and `onOpenActiveFocus: () -> Unit` so both `Focus` on an idle task and the `"Open Focus"` snackbar shortcut route cleanly to `FocusSession`.
