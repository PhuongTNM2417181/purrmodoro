package com.purrmodoro.app.feature.tasks.viewmodel

import com.purrmodoro.app.domain.model.ActiveTimerLinkState
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TagColorPalette
import com.purrmodoro.app.domain.model.TaskBonusIneligibilityReason
import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskValidationError

data class TaskCardUiModel(
    val task: TaskItem,
    val isOverdue: Boolean,
    val isFocusReady: Boolean,
    val isLockedByActiveTimer: Boolean
)

data class TaskEditorDraft(
    val editingTaskId: Long? = null,
    val title: String = "",
    val selectedTagId: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val deadlineEpochMs: Long? = null,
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
    val selectedTaskIds: Set<Long> = emptySet(),
    val isBatchTagDialogOpen: Boolean = false,
    val isBatchDeleteDialogOpen: Boolean = false,
    val pendingDeleteTask: TaskItem? = null,
    val pendingDeleteTag: Tag? = null,
    val snackbarMessage: TasksSnackbarMessage? = null
) {
    val isSelectionMode: Boolean
        get() = selectedTaskIds.isNotEmpty()
}

sealed interface TasksSnackbarMessage {
    data object BonusAwarded : TasksSnackbarMessage
    data class CompletedWithoutBonus(val reason: TaskBonusIneligibilityReason) : TasksSnackbarMessage
    data object BlockedByActiveTimer : TasksSnackbarMessage
    data object AnotherTimerRunning : TasksSnackbarMessage
    data class BatchTagUpdated(val count: Int, val tagName: String?) : TasksSnackbarMessage
    data class BatchDeleted(val deletedCount: Int, val skippedActive: Boolean) : TasksSnackbarMessage
}

sealed interface TasksUiEffect {
    data class NavigateToFocusTask(val taskId: Long) : TasksUiEffect
    data object NavigateToActiveFocus : TasksUiEffect
}
