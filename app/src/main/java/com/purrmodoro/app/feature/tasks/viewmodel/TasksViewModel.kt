package com.purrmodoro.app.feature.tasks.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.purrmodoro.app.core.platform.ClockProvider
import com.purrmodoro.app.domain.model.ActiveTimerLinkState
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TagColorPalette
import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.domain.model.TaskValidationError
import com.purrmodoro.app.domain.repository.TagMutationResult
import com.purrmodoro.app.domain.repository.TaskBlockedByActiveTimerException
import com.purrmodoro.app.domain.repository.TaskMutationResult
import com.purrmodoro.app.domain.repository.TaskRepository
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.domain.tasks.TaskSorter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModel(
    private val taskRepository: TaskRepository,
    private val taskSorter: TaskSorter,
    private val localDateResolver: LocalDateResolver,
    private val clockProvider: ClockProvider
) : ViewModel() {

    private data class LocalUiOverrides(
        val selectedStatusFilter: TaskFilter = TaskFilter.ALL,
        val selectedTagId: Long? = null,
        val selectedTaskIds: Set<Long> = emptySet(),
        val isBatchTagDialogOpen: Boolean = false,
        val isBatchDeleteDialogOpen: Boolean = false,
        val pendingDeleteTask: TaskItem? = null,
        val pendingDeleteTag: Tag? = null,
        val snackbarMessage: TasksSnackbarMessage? = null
    )

    private val localOverrides = MutableStateFlow(LocalUiOverrides())
    private val _taskEditorState = MutableStateFlow<TaskEditorDraft?>(null)
    val taskEditorState: StateFlow<TaskEditorDraft?> = _taskEditorState.asStateFlow()
    private val _tagEditorState = MutableStateFlow<TagEditorDraft?>(null)
    val tagEditorState: StateFlow<TagEditorDraft?> = _tagEditorState.asStateFlow()
    private val nowEpochMsFlow = MutableStateFlow(clockProvider.nowEpochMs())
    private val _effects = MutableSharedFlow<TasksUiEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<TasksUiEffect> = _effects.asSharedFlow()
    private val togglingTaskIds = mutableSetOf<Long>()

    private val dailyBonusCountFlow: Flow<Int> = nowEpochMsFlow
        .map { localDateResolver.toLocalDateString(it) }
        .distinctUntilChanged()
        .flatMapLatest { localDate -> taskRepository.observeDailyBonusCount(localDate) }

    val uiState: StateFlow<TasksUiState> = combine(
        combine(
            taskRepository.observeTasksWithTags(),
            taskRepository.observeTags(),
            dailyBonusCountFlow,
            taskRepository.observeActiveTimerLink(),
            nowEpochMsFlow
        ) { tasks, tags, dailyBonusCount, activeTimerLink, nowEpochMs ->
            RepositorySnapshot(
                tasks = tasks,
                tags = tags,
                dailyBonusCount = dailyBonusCount,
                activeTimerLink = activeTimerLink,
                nowEpochMs = nowEpochMs
            )
        },
        localOverrides
    ) { snapshot, overrides ->
        val effectiveSelectedTagId = overrides.selectedTagId?.takeIf { selectedId ->
            snapshot.tags.any { it.tagId == selectedId }
        }
        val filteredAndSorted = taskSorter.filterAndSort(
            tasks = snapshot.tasks,
            statusFilter = overrides.selectedStatusFilter,
            selectedTagId = effectiveSelectedTagId
        )

        val cardModels = filteredAndSorted.map { task ->
            val isOverdue = task.isOverdueAt(snapshot.nowEpochMs)
            val isLocked = snapshot.activeTimerLink.isTimerActive &&
                snapshot.activeTimerLink.linkedTaskId == task.taskId
            val isFocusReady = task.status == TaskStatus.ACTIVE &&
                !task.completionBonusClaimed &&
                !isOverdue &&
                task.totalFocusedMinutes >= EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES &&
                snapshot.dailyBonusCount < EconomyConfig.TASK_DAILY_BONUS_CAP

            TaskCardUiModel(
                task = task,
                isOverdue = isOverdue,
                isFocusReady = isFocusReady,
                isLockedByActiveTimer = isLocked
            )
        }

        val visibleIds = cardModels.map { it.task.taskId }.toSet()
        val effectiveSelectedTaskIds = overrides.selectedTaskIds.intersect(visibleIds)

        TasksUiState(
            tasks = cardModels,
            hasAnyTasksInDatabase = snapshot.tasks.isNotEmpty(),
            tags = snapshot.tags,
            selectedStatusFilter = overrides.selectedStatusFilter,
            selectedTagId = effectiveSelectedTagId,
            dailyBonusCount = snapshot.dailyBonusCount,
            dailyBonusCap = EconomyConfig.TASK_DAILY_BONUS_CAP,
            activeTimerLink = snapshot.activeTimerLink,
            selectedTaskIds = effectiveSelectedTaskIds,
            isBatchTagDialogOpen = overrides.isBatchTagDialogOpen && effectiveSelectedTaskIds.isNotEmpty(),
            isBatchDeleteDialogOpen = overrides.isBatchDeleteDialogOpen && effectiveSelectedTaskIds.isNotEmpty(),
            pendingDeleteTask = overrides.pendingDeleteTask,
            pendingDeleteTag = overrides.pendingDeleteTag,
            snackbarMessage = overrides.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TasksUiState()
    )

    fun onEvent(event: TasksUiEvent) {
        when (event) {
            is TasksUiEvent.SelectStatusFilter -> {
                localOverrides.update { it.copy(selectedStatusFilter = event.filter) }
            }

            is TasksUiEvent.SelectTagFilter -> {
                localOverrides.update { it.copy(selectedTagId = event.tagId) }
            }

            is TasksUiEvent.ToggleTaskCompletion -> handleToggleTaskCompletion(event.taskId)

            is TasksUiEvent.RequestFocusTask -> handleRequestFocusTask(event.taskId)

            TasksUiEvent.OpenCreateTaskModal -> {
                val preselectedTagId = uiState.value.selectedTagId
                _taskEditorState.value = TaskEditorDraft(selectedTagId = preselectedTagId)
            }

            is TasksUiEvent.OpenEditTaskModal -> {
                val task = event.task
                _taskEditorState.value = TaskEditorDraft(
                    editingTaskId = task.taskId,
                    title = task.title,
                    selectedTagId = task.tag?.tagId,
                    priority = task.priority,
                    deadlineEpochMs = task.deadlineEpochMs
                )
            }

            TasksUiEvent.DismissTaskModal -> {
                _taskEditorState.value = null
                _tagEditorState.value = null
            }

            is TasksUiEvent.UpdateTaskDraft -> {
                _taskEditorState.update { draft ->
                    draft ?: return@update null
                    draft.copy(
                        title = event.title ?: draft.title,
                        selectedTagId = if (event.clearTag) null else (event.tagId ?: draft.selectedTagId),
                        priority = event.priority ?: draft.priority,
                        deadlineEpochMs = if (event.clearDeadline) {
                            null
                        } else {
                            event.deadlineEpochMs ?: draft.deadlineEpochMs
                        },
                        titleError = if (event.title != null) null else draft.titleError,
                        deadlineError = if (event.clearDeadline || event.deadlineEpochMs != null) {
                            null
                        } else {
                            draft.deadlineError
                        }
                    )
                }
            }

            TasksUiEvent.SaveTaskDraft -> handleSaveTaskDraft()

            is TasksUiEvent.RequestDeleteTask -> {
                val activeLink = uiState.value.activeTimerLink
                if (activeLink.isTimerActive && activeLink.linkedTaskId == event.task.taskId) {
                    _taskEditorState.value = null
                    localOverrides.update {
                        it.copy(snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer)
                    }
                } else {
                    localOverrides.update { it.copy(pendingDeleteTask = event.task) }
                }
            }

            TasksUiEvent.ConfirmDeleteTask -> handleConfirmDeleteTask()

            TasksUiEvent.DismissDeleteTask -> {
                localOverrides.update { it.copy(pendingDeleteTask = null) }
            }

            TasksUiEvent.OpenCreateTagEditor -> {
                _tagEditorState.value = TagEditorDraft(colorHex = TagColorPalette.DEFAULT_HEX)
            }

            is TasksUiEvent.OpenEditTagEditor -> {
                _tagEditorState.value = TagEditorDraft(
                    editingTagId = event.tag.tagId,
                    name = event.tag.name,
                    colorHex = event.tag.customColorHex
                )
            }

            TasksUiEvent.DismissTagEditor -> {
                _tagEditorState.value = null
            }

            is TasksUiEvent.UpdateTagDraft -> {
                _tagEditorState.update { draft ->
                    draft ?: return@update null
                    draft.copy(
                        name = event.name ?: draft.name,
                        colorHex = event.colorHex ?: draft.colorHex,
                        error = null
                    )
                }
            }

            TasksUiEvent.SaveTagDraft -> handleSaveTagDraft()

            is TasksUiEvent.RequestDeleteTag -> {
                localOverrides.update { it.copy(pendingDeleteTag = event.tag) }
            }

            TasksUiEvent.ConfirmDeleteTag -> handleConfirmDeleteTag()

            TasksUiEvent.DismissDeleteTag -> {
                localOverrides.update { it.copy(pendingDeleteTag = null) }
            }

            is TasksUiEvent.ToggleTaskSelection -> handleToggleTaskSelection(event.taskId)

            TasksUiEvent.SelectAllVisibleTasks -> handleSelectAllVisibleTasks()

            TasksUiEvent.ClearTaskSelection -> {
                localOverrides.update {
                    it.copy(
                        selectedTaskIds = emptySet(),
                        isBatchTagDialogOpen = false,
                        isBatchDeleteDialogOpen = false
                    )
                }
            }

            TasksUiEvent.OpenBatchTagDialog -> {
                if (uiState.value.selectedTaskIds.isNotEmpty()) {
                    localOverrides.update { it.copy(isBatchTagDialogOpen = true) }
                }
            }

            TasksUiEvent.DismissBatchTagDialog -> {
                localOverrides.update { it.copy(isBatchTagDialogOpen = false) }
            }

            is TasksUiEvent.ApplyBatchTag -> handleApplyBatchTag(event.tagId)

            TasksUiEvent.RequestBatchDelete -> handleRequestBatchDelete()

            TasksUiEvent.DismissBatchDelete -> {
                localOverrides.update { it.copy(isBatchDeleteDialogOpen = false) }
            }

            TasksUiEvent.ConfirmBatchDelete -> handleConfirmBatchDelete()

            TasksUiEvent.RefreshClock -> {
                nowEpochMsFlow.value = clockProvider.nowEpochMs()
            }

            TasksUiEvent.DismissSnackbar -> {
                localOverrides.update { it.copy(snackbarMessage = null) }
            }
        }
    }

    private fun handleToggleTaskSelection(taskId: Long) {
        val visibleIds = uiState.value.tasks.map { it.task.taskId }.toSet()
        if (taskId !in visibleIds) return
        localOverrides.update { current ->
            val currentVisibleSelection = current.selectedTaskIds.intersect(visibleIds)
            val updated = if (taskId in currentVisibleSelection) {
                currentVisibleSelection - taskId
            } else {
                currentVisibleSelection + taskId
            }
            current.copy(
                selectedTaskIds = updated,
                isBatchTagDialogOpen = if (updated.isEmpty()) false else current.isBatchTagDialogOpen,
                isBatchDeleteDialogOpen = if (updated.isEmpty()) false else current.isBatchDeleteDialogOpen
            )
        }
    }

    private fun handleSelectAllVisibleTasks() {
        val visibleIds = uiState.value.tasks.map { it.task.taskId }.toSet()
        if (visibleIds.isEmpty()) return
        localOverrides.update { current ->
            val currentVisibleSelection = current.selectedTaskIds.intersect(visibleIds)
            val updated = if (currentVisibleSelection.size == visibleIds.size) {
                emptySet()
            } else {
                visibleIds
            }
            current.copy(selectedTaskIds = updated)
        }
    }

    private fun handleApplyBatchTag(tagId: Long?) {
        val targetIds = uiState.value.selectedTaskIds
        if (targetIds.isEmpty()) return
        val tagName = tagId?.let { id -> uiState.value.tags.firstOrNull { it.tagId == id }?.name }
        viewModelScope.launch {
            val updatedCount = taskRepository.updateTasksTag(targetIds, tagId)
            localOverrides.update {
                it.copy(
                    selectedTaskIds = emptySet(),
                    isBatchTagDialogOpen = false,
                    snackbarMessage = if (updatedCount > 0) {
                        TasksSnackbarMessage.BatchTagUpdated(updatedCount, tagName)
                    } else {
                        it.snackbarMessage
                    }
                )
            }
        }
    }

    private fun handleRequestBatchDelete() {
        val state = uiState.value
        if (state.selectedTaskIds.isEmpty()) return
        val activeId = if (state.activeTimerLink.isTimerActive) state.activeTimerLink.linkedTaskId else null
        if (state.selectedTaskIds.size == 1 && activeId != null && activeId in state.selectedTaskIds) {
            localOverrides.update {
                it.copy(
                    selectedTaskIds = emptySet(),
                    isBatchDeleteDialogOpen = false,
                    snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer
                )
            }
        } else {
            localOverrides.update { it.copy(isBatchDeleteDialogOpen = true) }
        }
    }

    private fun handleConfirmBatchDelete() {
        val targetIds = uiState.value.selectedTaskIds
        if (targetIds.isEmpty()) {
            localOverrides.update { it.copy(isBatchDeleteDialogOpen = false) }
            return
        }
        viewModelScope.launch {
            val result = taskRepository.deleteTasksBatch(targetIds)
            nowEpochMsFlow.value = clockProvider.nowEpochMs()
            val message = when {
                result.deletedCount == 0 && result.skippedActiveTaskId != null ->
                    TasksSnackbarMessage.BlockedByActiveTimer
                result.deletedCount > 0 ->
                    TasksSnackbarMessage.BatchDeleted(
                        deletedCount = result.deletedCount,
                        skippedActive = result.skippedActiveTaskId != null
                    )
                else -> null
            }
            localOverrides.update {
                it.copy(
                    selectedTaskIds = emptySet(),
                    isBatchDeleteDialogOpen = false,
                    snackbarMessage = message ?: it.snackbarMessage
                )
            }
        }
    }

    private fun handleToggleTaskCompletion(taskId: Long) {
        val activeLink = uiState.value.activeTimerLink
        if (activeLink.isTimerActive && activeLink.linkedTaskId == taskId) {
            localOverrides.update {
                it.copy(snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer)
            }
            return
        }

        if (!togglingTaskIds.add(taskId)) {
            return
        }
        viewModelScope.launch {
            try {
                val result = taskRepository.toggleTaskCompletion(taskId)
                nowEpochMsFlow.value = clockProvider.nowEpochMs()

                result.onSuccess { completion ->
                    val message = when {
                        completion.coinsAwarded > 0 -> TasksSnackbarMessage.BonusAwarded
                        completion.ineligibilityReason != null ->
                            TasksSnackbarMessage.CompletedWithoutBonus(completion.ineligibilityReason)
                        else -> null
                    }
                    if (message != null) {
                        localOverrides.update { it.copy(snackbarMessage = message) }
                    }
                }.onFailure { throwable ->
                    if (throwable is TaskBlockedByActiveTimerException) {
                        localOverrides.update {
                            it.copy(snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer)
                        }
                    }
                }
            } finally {
                togglingTaskIds.remove(taskId)
            }
        }
    }

    private fun handleRequestFocusTask(taskId: Long) {
        val activeLink = uiState.value.activeTimerLink
        when {
            !activeLink.isTimerActive -> {
                _effects.tryEmit(TasksUiEffect.NavigateToFocusTask(taskId))
            }
            activeLink.linkedTaskId == taskId -> {
                _effects.tryEmit(TasksUiEffect.NavigateToActiveFocus)
            }
            else -> {
                // Per 002-pomodoro-timer spec: navigate to FocusSession preserving active session and showing notice.
                _effects.tryEmit(TasksUiEffect.NavigateToFocusTask(taskId))
            }
        }
    }

    private fun handleSaveTaskDraft() {
        val draft = _taskEditorState.value ?: return
        viewModelScope.launch {
            val result = if (draft.editingTaskId == null) {
                taskRepository.createTask(
                    title = draft.title,
                    tagId = draft.selectedTagId,
                    priority = draft.priority,
                    deadlineEpochMs = draft.deadlineEpochMs
                )
            } else {
                taskRepository.updateTask(
                    taskId = draft.editingTaskId,
                    title = draft.title,
                    tagId = draft.selectedTagId,
                    priority = draft.priority,
                    deadlineEpochMs = draft.deadlineEpochMs
                )
            }

            when (result) {
                is TaskMutationResult.Success -> {
                    _taskEditorState.value = null
                    _tagEditorState.value = null
                    nowEpochMsFlow.value = clockProvider.nowEpochMs()
                }
                is TaskMutationResult.ValidationFailed -> {
                    _taskEditorState.update { current ->
                        current ?: return@update null
                        if (result.error is TaskValidationError.PastDeadline) {
                            current.copy(deadlineError = result.error)
                        } else {
                            current.copy(titleError = result.error)
                        }
                    }
                }
                is TaskMutationResult.BlockedByActiveTimer -> {
                    localOverrides.update {
                        it.copy(snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer)
                    }
                }
                TaskMutationResult.NotFound -> {
                    _taskEditorState.value = null
                }
            }
        }
    }

    private fun handleConfirmDeleteTask() {
        val target = localOverrides.value.pendingDeleteTask ?: return
        viewModelScope.launch {
            val result = taskRepository.deleteTask(target.taskId)
            nowEpochMsFlow.value = clockProvider.nowEpochMs()
            when (result) {
                is TaskMutationResult.BlockedByActiveTimer -> {
                    _taskEditorState.value = null
                    localOverrides.update {
                        it.copy(
                            pendingDeleteTask = null,
                            snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer
                        )
                    }
                }
                else -> {
                    localOverrides.update { it.copy(pendingDeleteTask = null) }
                    if (_taskEditorState.value?.editingTaskId == target.taskId) {
                        _taskEditorState.value = null
                    }
                }
            }
        }
    }

    private fun handleSaveTagDraft() {
        val draft = _tagEditorState.value ?: return
        viewModelScope.launch {
            val result = if (draft.editingTagId == null) {
                taskRepository.createTag(draft.name, draft.colorHex)
            } else {
                taskRepository.updateTag(draft.editingTagId, draft.name, draft.colorHex)
            }

            when (result) {
                is TagMutationResult.Success -> {
                    _tagEditorState.value = null
                    if (draft.editingTagId == null) {
                        _taskEditorState.update { current ->
                            current?.copy(selectedTagId = result.tagId)
                        }
                    }
                }
                is TagMutationResult.ValidationFailed -> {
                    _tagEditorState.update { current ->
                        current?.copy(error = result.error)
                    }
                }
                TagMutationResult.NotFound -> {
                    _tagEditorState.value = null
                }
            }
        }
    }

    private fun handleConfirmDeleteTag() {
        val target = localOverrides.value.pendingDeleteTag ?: return
        viewModelScope.launch {
            taskRepository.deleteTag(target.tagId)
            localOverrides.update { state ->
                val resetFilter = if (state.selectedTagId == target.tagId) null else state.selectedTagId
                state.copy(
                    pendingDeleteTag = null,
                    selectedTagId = resetFilter
                )
            }
            _taskEditorState.update { draft ->
                if (draft?.selectedTagId == target.tagId) draft.copy(selectedTagId = null) else draft
            }
            if (_tagEditorState.value?.editingTagId == target.tagId) {
                _tagEditorState.value = null
            }
        }
    }

    private data class RepositorySnapshot(
        val tasks: List<TaskItem>,
        val tags: List<Tag>,
        val dailyBonusCount: Int,
        val activeTimerLink: ActiveTimerLinkState,
        val nowEpochMs: Long
    )
}
