package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskBonusIneligibilityReason
import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.feature.tasks.viewmodel.TagEditorDraft
import com.purrmodoro.app.feature.tasks.viewmodel.TaskCardUiModel
import com.purrmodoro.app.feature.tasks.viewmodel.TaskEditorDraft
import com.purrmodoro.app.feature.tasks.viewmodel.TasksSnackbarMessage
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEvent
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private val TASK_STATUS_FILTERS = listOf(TaskFilter.ALL, TaskFilter.ACTIVE, TaskFilter.COMPLETED)
private val TASK_STATUS_TAB_LABELS = listOf("ALL", "ACTIVE", "DONE")

@Composable
fun TasksScreen(
    uiState: TasksUiState,
    localDateResolver: LocalDateResolver,
    onEvent: (TasksUiEvent) -> Unit,
    onOpenActiveFocus: () -> Unit,
    modifier: Modifier = Modifier,
    taskEditorState: StateFlow<TaskEditorDraft?> = remember { MutableStateFlow(null) },
    tagEditorState: StateFlow<TagEditorDraft?> = remember { MutableStateFlow(null) }
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val spacing = PurrmodoroTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Active-screen 30s clock ticker for live OVERDUE & midnight rollover (zero work off-screen)
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            onEvent(TasksUiEvent.RefreshClock)
        }
    }

    DisposableEffect(lifecycleOwner) {
        var skipInitialResume = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (skipInitialResume) {
                    skipInitialResume = false
                } else {
                    onEvent(TasksUiEvent.RefreshClock)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        val (text, actionLabel) = when (message) {
            TasksSnackbarMessage.BonusAwarded ->
                "+${EconomyConfig.TASK_COMPLETION_BONUS_COINS} Fish Coins! Task bonus claimed." to null
            is TasksSnackbarMessage.CompletedWithoutBonus ->
                message.reason.toSnackbarMessage() to null
            TasksSnackbarMessage.BlockedByActiveTimer ->
                "Finish or cancel your active Focus session first." to "OPEN FOCUS"
            TasksSnackbarMessage.AnotherTimerRunning ->
                "A Focus session is already running." to "OPEN FOCUS"
        }
        val result = snackbarHostState.showSnackbar(
            message = text,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && actionLabel != null) {
            onOpenActiveFocus()
        }
        onEvent(TasksUiEvent.DismissSnackbar)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            // Daily Anti-Farm Reward Banner (FR-020)
            DailyTaskBonusBanner(
                claimedCount = uiState.dailyBonusCount,
                dailyCap = uiState.dailyBonusCap
            )

            // Status filter chips: All / Active / Done
            PurrSegmentedTabs(
                tabs = TASK_STATUS_TAB_LABELS,
                selectedIndex = TASK_STATUS_FILTERS.indexOf(uiState.selectedStatusFilter).coerceAtLeast(0),
                onSelect = { idx -> onEvent(TasksUiEvent.SelectStatusFilter(TASK_STATUS_FILTERS[idx])) }
            )

            // Horizontally scrollable single-select Tag filter row (omitted when zero tags exist)
            if (uiState.tags.isNotEmpty()) {
                TagFilterRow(
                    tags = uiState.tags,
                    selectedTagId = uiState.selectedTagId,
                    onSelectTag = { tagId -> onEvent(TasksUiEvent.SelectTagFilter(tagId)) }
                )
            }

            // Task list or Empty State
            if (uiState.tasks.isEmpty()) {
                TasksEmptyState(
                    hasAnyTasks = uiState.hasAnyTasksInDatabase,
                    onResetFilters = {
                        onEvent(TasksUiEvent.SelectStatusFilter(TaskFilter.ALL))
                        onEvent(TasksUiEvent.SelectTagFilter(null))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(
                        items = uiState.tasks,
                        key = { it.task.taskId },
                        contentType = { "task_card" }
                    ) { cardModel ->
                        TaskCard(
                            model = cardModel,
                            onToggleCompletion = {
                                onEvent(TasksUiEvent.ToggleTaskCompletion(cardModel.task.taskId))
                            },
                            onEdit = {
                                onEvent(TasksUiEvent.OpenEditTaskModal(cardModel.task))
                            },
                            onFocus = {
                                onEvent(TasksUiEvent.RequestFocusTask(cardModel.task.taskId))
                            }
                        )
                    }
                }
            }
        }

        // Compact square "+" FAB in bottom-right corner
        TasksAddFab(
            onClick = { onEvent(TasksUiEvent.OpenCreateTaskModal) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(spacing.lg)
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = spacing.lg, end = 84.dp, bottom = spacing.lg)
        ) { snackbarData ->
            val isBonus = uiState.snackbarMessage is TasksSnackbarMessage.BonusAwarded
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .retroLedgeSurface(
                        shape = PurrmodoroTheme.shapes.medium,
                        containerColor = if (isBonus) colors.rarityLegendaryBg else colors.surface,
                        borderColor = colors.inkBorder,
                        ledgeColor = colors.surfaceLedge,
                        borderWidth = 2.dp,
                        ledgeHeight = 3.dp
                    )
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = snackbarData.visuals.message,
                    style = typography.bodyRegular,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                snackbarData.visuals.actionLabel?.let { label ->
                    Text(
                        text = label,
                        style = typography.labelBadge,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(PurrmodoroTheme.shapes.small)
                            .clickable(role = Role.Button) { snackbarData.performAction() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    // Isolated modal host so keystrokes in AddEditTaskModal / AddEditTagDialog never recompose TasksScreen
    TasksEditorModalHost(
        taskEditorState = taskEditorState,
        tagEditorState = tagEditorState,
        tasks = uiState.tasks,
        tags = uiState.tags,
        localDateResolver = localDateResolver,
        onEvent = onEvent
    )

    // History-safe Delete Task Confirmation
    uiState.pendingDeleteTask?.let { task ->
        ConfirmDeleteTaskDialog(
            task = task,
            onConfirm = { onEvent(TasksUiEvent.ConfirmDeleteTask) },
            onDismiss = { onEvent(TasksUiEvent.DismissDeleteTask) }
        )
    }

    // Unlink-safe Delete Tag Confirmation
    uiState.pendingDeleteTag?.let { tag ->
        ConfirmDeleteTagDialog(
            tag = tag,
            onConfirm = { onEvent(TasksUiEvent.ConfirmDeleteTag) },
            onDismiss = { onEvent(TasksUiEvent.DismissDeleteTag) }
        )
    }
}

@Composable
private fun TasksEditorModalHost(
    taskEditorState: StateFlow<TaskEditorDraft?>,
    tagEditorState: StateFlow<TagEditorDraft?>,
    tasks: List<TaskCardUiModel>,
    tags: List<Tag>,
    localDateResolver: LocalDateResolver,
    onEvent: (TasksUiEvent) -> Unit
) {
    val taskDraft by taskEditorState.collectAsStateWithLifecycle()
    taskDraft?.let { draft ->
        val editingTask = remember(draft.editingTaskId, tasks) {
            draft.editingTaskId?.let { id ->
                tasks.firstOrNull { it.task.taskId == id }?.task
            }
        }
        AddEditTaskModal(
            draft = draft,
            tags = tags,
            editingTask = editingTask,
            localDateResolver = localDateResolver,
            onEvent = onEvent
        )
    }

    val tagDraft by tagEditorState.collectAsStateWithLifecycle()
    tagDraft?.let { draft ->
        AddEditTagDialog(
            draft = draft,
            onEvent = onEvent
        )
    }
}

@Composable
private fun DailyTaskBonusBanner(
    claimedCount: Int,
    dailyCap: Int
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val isCapReached = claimedCount >= dailyCap

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .retroLedgeSurface(
                shape = PurrmodoroTheme.shapes.medium,
                containerColor = if (isCapReached) colors.surfaceSubtle else colors.rarityLegendaryBg,
                borderColor = colors.border,
                ledgeColor = colors.border,
                borderWidth = 1.5.dp,
                ledgeHeight = 2.dp
            )
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "Today's Task Bonus: $claimedCount / $dailyCap",
            style = typography.labelBadge,
            color = colors.textPrimary
        )
        Text(
            text = if (isCapReached) {
                "Daily bonus limit reached · resets at midnight"
            } else {
                "+${EconomyConfig.TASK_COMPLETION_BONUS_COINS} coins after ≥${EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES}m focus (on time)"
            },
            style = typography.bodyRegular,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TagFilterRow(
    tags: List<Tag>,
    selectedTagId: Long?,
    onSelectTag: (Long?) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "all_tags") {
            TagFilterChip(
                label = "All Tags",
                customHex = null,
                selected = selectedTagId == null,
                onClick = { onSelectTag(null) }
            )
        }
        items(items = tags, key = { it.tagId }) { tag ->
            TagFilterChip(
                label = tag.name,
                customHex = tag.customColorHex,
                selected = selectedTagId == tag.tagId,
                onClick = { onSelectTag(tag.tagId) }
            )
        }
    }
}

@Composable
private fun TagFilterChip(
    label: String,
    customHex: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.pill
    val parsedColor = remember(customHex) { customHex?.let(TagColorUtils::parseTagHexColor) }
    val bgColor = when {
        selected && parsedColor != null -> parsedColor
        selected -> colors.primary
        else -> colors.surface
    }
    val fgColor = remember(selected, parsedColor, colors.onPrimary, colors.textPrimary) {
        when {
            selected && parsedColor != null -> TagColorUtils.contrastingTagTextColor(parsedColor)
            selected -> colors.onPrimary
            else -> colors.textPrimary
        }
    }

    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (selected) 2.dp else 1.5.dp,
                color = if (selected) colors.inkBorder else colors.border,
                shape = shape
            )
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (parsedColor != null && !selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(parsedColor)
                    .border(1.dp, colors.inkBorder, CircleShape)
            )
        }
        Text(
            text = label,
            style = PurrmodoroTheme.typography.labelBadge,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TasksAddFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.medium
    val ledgeHeight = 4.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "TasksAddFabPressOffset"
    )

    Box(
        modifier = modifier
            .size(56.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .retroLedgeSurface(
                shape = shape,
                containerColor = colors.primary,
                borderColor = colors.inkBorder,
                ledgeColor = colors.surfaceLedge,
                borderWidth = 2.dp,
                ledgeHeight = ledgeHeight,
                pressOffsetPx = { pressOffsetPxState.value }
            )
            .padding(bottom = ledgeHeight),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "+",
            style = PurrmodoroTheme.typography.headlineScreen,
            color = colors.onPrimary,
            maxLines = 1,
            modifier = Modifier.graphicsLayer { translationY = pressOffsetPxState.value }
        )
    }
}

@Composable
private fun TasksEmptyState(
    hasAnyTasks: Boolean,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = if (hasAnyTasks) "NO MATCHING TASKS" else "YOUR TASK LIST IS CLEAR",
                style = typography.headlineScreen,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasAnyTasks) {
                    "No tasks match the current status and tag filter."
                } else {
                    "No tasks yet — add one or start Free Focus!"
                },
                style = typography.bodyRegular,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (hasAnyTasks) {
                Spacer(modifier = Modifier.height(4.dp))
                PurrButton(
                    onClick = onResetFilters,
                    variant = PurrButtonVariant.Outline
                ) {
                    Text("RESET FILTERS")
                }
            }
        }
    }
}

private fun TaskBonusIneligibilityReason.toSnackbarMessage(): String = when (this) {
    TaskBonusIneligibilityReason.INSUFFICIENT_FOCUS ->
        "Done! Focus ≥${EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES}m on a task to earn +${EconomyConfig.TASK_COMPLETION_BONUS_COINS} coins."
    TaskBonusIneligibilityReason.OVERDUE ->
        "Done! No +${EconomyConfig.TASK_COMPLETION_BONUS_COINS} bonus because this task is overdue."
    TaskBonusIneligibilityReason.DAILY_CAP_REACHED ->
        "Done! Today's ${EconomyConfig.TASK_DAILY_BONUS_CAP}/${EconomyConfig.TASK_DAILY_BONUS_CAP} task bonus limit is reached."
    TaskBonusIneligibilityReason.ALREADY_CLAIMED ->
        "Done! This task's +${EconomyConfig.TASK_COMPLETION_BONUS_COINS} bonus was already claimed."
    TaskBonusIneligibilityReason.NONE_ELIGIBLE ->
        "Task done!"
}
