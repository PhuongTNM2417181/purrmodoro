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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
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
        val taskEditor: TaskEditorDraft? = null,
        val tagEditor: TagEditorDraft? = null,
        val pendingDeleteTask: TaskItem? = null,
        val pendingDeleteTag: Tag? = null,
        val snackbarMessage: TasksSnackbarMessage? = null
    )

    private val localOverrides = MutableStateFlow(LocalUiOverrides())
    private val manualClockTick = MutableStateFlow(clockProvider.nowEpochMs())
    private val _effects = MutableSharedFlow<TasksUiEffect>(extraBufferCapacity = 4)
    val effects: SharedFlow<TasksUiEffect> = _effects.asSharedFlow()

    private val periodicClockTick: Flow<Long> = flow {
        while (true) {
            emit(clockProvider.nowEpochMs())
            delay(CLOCK_TICK_INTERVAL_MS)
        }
    }

    private val nowEpochMsFlow: Flow<Long> = merge(manualClockTick, periodicClockTick)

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
                bonusStatusText = buildBonusStatusText(
                    task = task,
                    isOverdue = isOverdue,
                    dailyBonusCount = snapshot.dailyBonusCount
                ),
                isFocusReady = isFocusReady,
                isLockedByActiveTimer = isLocked
            )
        }

        TasksUiState(
            tasks = cardModels,
            hasAnyTasksInDatabase = snapshot.tasks.isNotEmpty(),
            tags = snapshot.tags,
            selectedStatusFilter = overrides.selectedStatusFilter,
            selectedTagId = effectiveSelectedTagId,
            dailyBonusCount = snapshot.dailyBonusCount,
            dailyBonusCap = EconomyConfig.TASK_DAILY_BONUS_CAP,
            activeTimerLink = snapshot.activeTimerLink,
            taskEditor = overrides.taskEditor,
            tagEditor = overrides.tagEditor,
            pendingDeleteTask = overrides.pendingDeleteTask,
            pendingDeleteTag = overrides.pendingDeleteTag,
            snackbarMessage = overrides.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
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
                localOverrides.update {
                    it.copy(
                        taskEditor = TaskEditorDraft(selectedTagId = preselectedTagId)
                    )
                }
            }

            is TasksUiEvent.OpenEditTaskModal -> {
                val task = event.task
                localOverrides.update {
                    it.copy(
                        taskEditor = TaskEditorDraft(
                            editingTaskId = task.taskId,
                            title = task.title,
                            selectedTagId = task.tag?.tagId,
                            priority = task.priority,
                            deadlineEpochMs = task.deadlineEpochMs,
                            originalDeadlineEpochMs = task.deadlineEpochMs
                        )
                    )
                }
            }

            TasksUiEvent.DismissTaskModal -> {
                localOverrides.update { it.copy(taskEditor = null, tagEditor = null) }
            }

            is TasksUiEvent.UpdateTaskDraft -> {
                localOverrides.update { state ->
                    val draft = state.taskEditor ?: return@update state
                    state.copy(
                        taskEditor = draft.copy(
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
                    )
                }
            }

            TasksUiEvent.SaveTaskDraft -> handleSaveTaskDraft()

            is TasksUiEvent.RequestDeleteTask -> {
                val activeLink = uiState.value.activeTimerLink
                if (activeLink.isTimerActive && activeLink.linkedTaskId == event.task.taskId) {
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
                localOverrides.update {
                    it.copy(tagEditor = TagEditorDraft(colorHex = TagColorPalette.DEFAULT_HEX))
                }
            }

            is TasksUiEvent.OpenEditTagEditor -> {
                localOverrides.update {
                    it.copy(
                        tagEditor = TagEditorDraft(
                            editingTagId = event.tag.tagId,
                            name = event.tag.name,
                            colorHex = event.tag.customColorHex
                        )
                    )
                }
            }

            TasksUiEvent.DismissTagEditor -> {
                localOverrides.update { it.copy(tagEditor = null) }
            }

            is TasksUiEvent.UpdateTagDraft -> {
                localOverrides.update { state ->
                    val draft = state.tagEditor ?: return@update state
                    state.copy(
                        tagEditor = draft.copy(
                            name = event.name ?: draft.name,
                            colorHex = event.colorHex ?: draft.colorHex,
                            error = null
                        )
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

            TasksUiEvent.RefreshClock -> {
                manualClockTick.value = clockProvider.nowEpochMs()
            }

            TasksUiEvent.DismissSnackbar -> {
                localOverrides.update { it.copy(snackbarMessage = null) }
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

        viewModelScope.launch {
            val result = taskRepository.toggleTaskCompletion(taskId)
            manualClockTick.value = clockProvider.nowEpochMs()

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
                localOverrides.update {
                    it.copy(snackbarMessage = TasksSnackbarMessage.AnotherTimerRunning)
                }
            }
        }
    }

    private fun handleSaveTaskDraft() {
        val draft = localOverrides.value.taskEditor ?: return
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
                    localOverrides.update { it.copy(taskEditor = null, tagEditor = null) }
                    manualClockTick.value = clockProvider.nowEpochMs()
                }
                is TaskMutationResult.ValidationFailed -> {
                    localOverrides.update { state ->
                        val current = state.taskEditor ?: return@update state
                        if (result.error is TaskValidationError.PastDeadline) {
                            state.copy(taskEditor = current.copy(deadlineError = result.error))
                        } else {
                            state.copy(taskEditor = current.copy(titleError = result.error))
                        }
                    }
                }
                is TaskMutationResult.BlockedByActiveTimer -> {
                    localOverrides.update {
                        it.copy(snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer)
                    }
                }
                TaskMutationResult.NotFound -> {
                    localOverrides.update { it.copy(taskEditor = null) }
                }
            }
        }
    }

    private fun handleConfirmDeleteTask() {
        val target = localOverrides.value.pendingDeleteTask ?: return
        viewModelScope.launch {
            val result = taskRepository.deleteTask(target.taskId)
            manualClockTick.value = clockProvider.nowEpochMs()
            when (result) {
                is TaskMutationResult.BlockedByActiveTimer -> {
                    localOverrides.update {
                        it.copy(
                            pendingDeleteTask = null,
                            snackbarMessage = TasksSnackbarMessage.BlockedByActiveTimer
                        )
                    }
                }
                else -> {
                    localOverrides.update { state ->
                        val closeEditor = state.taskEditor?.editingTaskId == target.taskId
                        state.copy(
                            pendingDeleteTask = null,
                            taskEditor = if (closeEditor) null else state.taskEditor
                        )
                    }
                }
            }
        }
    }

    private fun handleSaveTagDraft() {
        val draft = localOverrides.value.tagEditor ?: return
        viewModelScope.launch {
            val result = if (draft.editingTagId == null) {
                taskRepository.createTag(draft.name, draft.colorHex)
            } else {
                taskRepository.updateTag(draft.editingTagId, draft.name, draft.colorHex)
            }

            when (result) {
                is TagMutationResult.Success -> {
                    localOverrides.update { state ->
                        val updatedTaskEditor = if (draft.editingTagId == null && state.taskEditor != null) {
                            state.taskEditor.copy(selectedTagId = result.tagId)
                        } else {
                            state.taskEditor
                        }
                        state.copy(
                            tagEditor = null,
                            taskEditor = updatedTaskEditor
                        )
                    }
                }
                is TagMutationResult.ValidationFailed -> {
                    localOverrides.update { state ->
                        val current = state.tagEditor ?: return@update state
                        state.copy(tagEditor = current.copy(error = result.error))
                    }
                }
                TagMutationResult.NotFound -> {
                    localOverrides.update { it.copy(tagEditor = null) }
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
                val updatedTaskEditor = state.taskEditor?.let { draft ->
                    if (draft.selectedTagId == target.tagId) draft.copy(selectedTagId = null) else draft
                }
                val closeTagEditor = state.tagEditor?.editingTagId == target.tagId
                state.copy(
                    pendingDeleteTag = null,
                    selectedTagId = resetFilter,
                    taskEditor = updatedTaskEditor,
                    tagEditor = if (closeTagEditor) null else state.tagEditor
                )
            }
        }
    }

    private fun buildBonusStatusText(
        task: TaskItem,
        isOverdue: Boolean,
        dailyBonusCount: Int
    ): String {
        if (task.status == TaskStatus.COMPLETED) {
            return if (task.completionBonusClaimed) {
                "Bonus claimed (+${EconomyConfig.TASK_COMPLETION_BONUS_COINS}c)"
            } else {
                "Completed · ${task.totalFocusedMinutes}m focused"
            }
        }

        return when {
            task.completionBonusClaimed -> "Bonus already claimed"
            isOverdue -> "Overdue · +${EconomyConfig.TASK_COMPLETION_BONUS_COINS}c bonus unavailable"
            task.totalFocusedMinutes < EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES ->
                "${task.totalFocusedMinutes}/${EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES}m to unlock +${EconomyConfig.TASK_COMPLETION_BONUS_COINS}c"
            dailyBonusCount >= EconomyConfig.TASK_DAILY_BONUS_CAP ->
                "Focused >=${EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES}m · Daily bonus cap (${EconomyConfig.TASK_DAILY_BONUS_CAP}/${EconomyConfig.TASK_DAILY_BONUS_CAP}) reached"
            else ->
                "Focused >=${EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES}m · +${EconomyConfig.TASK_COMPLETION_BONUS_COINS}c ready"
        }
    }

    private data class RepositorySnapshot(
        val tasks: List<TaskItem>,
        val tags: List<Tag>,
        val dailyBonusCount: Int,
        val activeTimerLink: ActiveTimerLinkState,
        val nowEpochMs: Long
    )

    private companion object {
        const val CLOCK_TICK_INTERVAL_MS = 30_000L
    }
}
