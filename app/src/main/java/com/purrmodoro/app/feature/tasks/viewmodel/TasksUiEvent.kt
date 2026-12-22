package com.purrmodoro.app.feature.tasks.viewmodel

import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority

sealed interface TasksUiEvent {
    data class SelectStatusFilter(val filter: TaskFilter) : TasksUiEvent
    data class SelectTagFilter(val tagId: Long?) : TasksUiEvent
    data class ToggleTaskCompletion(val taskId: Long) : TasksUiEvent
    data class RequestFocusTask(val taskId: Long) : TasksUiEvent
    data object OpenCreateTaskModal : TasksUiEvent
    data class OpenEditTaskModal(val task: TaskItem) : TasksUiEvent
    data object DismissTaskModal : TasksUiEvent
    data class UpdateTaskDraft(
        val title: String? = null,
        val tagId: Long? = null,
        val clearTag: Boolean = false,
        val priority: TaskPriority? = null,
        val deadlineEpochMs: Long? = null,
        val clearDeadline: Boolean = false
    ) : TasksUiEvent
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
    data class ToggleTaskSelection(val taskId: Long) : TasksUiEvent
    data object SelectAllVisibleTasks : TasksUiEvent
    data object ClearTaskSelection : TasksUiEvent
    data object OpenBatchTagDialog : TasksUiEvent
    data object DismissBatchTagDialog : TasksUiEvent
    data class ApplyBatchTag(val tagId: Long?) : TasksUiEvent
    data object RequestBatchDelete : TasksUiEvent
    data object DismissBatchDelete : TasksUiEvent
    data object ConfirmBatchDelete : TasksUiEvent
    data object RefreshClock : TasksUiEvent
    data object DismissSnackbar : TasksUiEvent
}
