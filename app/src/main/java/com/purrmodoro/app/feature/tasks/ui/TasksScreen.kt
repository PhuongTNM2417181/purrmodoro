package com.purrmodoro.app.feature.tasks.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.purrmodoro.app.core.navigation.ActiveTimerBannerState
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.CatSprite
import com.purrmodoro.app.core.ui.components.CoinBadge
import com.purrmodoro.app.core.ui.components.FreeFocusTimerBanner
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskBonusIneligibilityReason
import com.purrmodoro.app.domain.model.TaskFilter
import com.purrmodoro.app.domain.model.TaskStatus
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
    coinBalance: Int = EconomyConfig.STARTER_FISH_COINS,
    onCoinClick: (() -> Unit)? = null,
    activeTimer: ActiveTimerBannerState? = null,
    taskEditorState: StateFlow<TaskEditorDraft?> = remember { MutableStateFlow(null) },
    tagEditorState: StateFlow<TagEditorDraft?> = remember { MutableStateFlow(null) }
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val spacing = PurrmodoroTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var showBonusInfoDialog by remember { mutableStateOf(false) }

    // Active-screen immediate + 30s clock ticker for live OVERDUE & midnight rollover (zero work off-screen)
    LaunchedEffect(Unit) {
        onEvent(TasksUiEvent.RefreshClock)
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

    BackHandler(enabled = uiState.isSelectionMode) {
        onEvent(TasksUiEvent.ClearTaskSelection)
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
            is TasksSnackbarMessage.BatchTagUpdated -> {
                val noun = if (message.count == 1) "task" else "tasks"
                val dest = message.tagName?.let { "\"$it\"" } ?: "No Tag"
                "Updated ${message.count} $noun to $dest." to null
            }
            is TasksSnackbarMessage.BatchDeleted -> {
                val noun = if (message.deletedCount == 1) "task" else "tasks"
                if (message.skippedActive) {
                    "Deleted ${message.deletedCount} $noun. Skipped 1 active Focus task." to "OPEN FOCUS"
                } else {
                    "Deleted ${message.deletedCount} $noun." to null
                }
            }
        }
        try {
            val result = snackbarHostState.showSnackbar(
                message = text,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && actionLabel != null) {
                onOpenActiveFocus()
            }
        } finally {
            onEvent(TasksUiEvent.DismissSnackbar)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Compact seamless Top Bar (switches to SelectionActionBar during multi-select)
            if (uiState.isSelectionMode) {
                SelectionActionBar(
                    selectedCount = uiState.selectedTaskIds.size,
                    allVisibleSelected = uiState.tasks.isNotEmpty() &&
                        uiState.selectedTaskIds.size == uiState.tasks.size,
                    onClear = { onEvent(TasksUiEvent.ClearTaskSelection) },
                    onToggleSelectAll = { onEvent(TasksUiEvent.SelectAllVisibleTasks) },
                    onBatchTag = { onEvent(TasksUiEvent.OpenBatchTagDialog) },
                    onBatchDelete = { onEvent(TasksUiEvent.RequestBatchDelete) }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.lg, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TASKS",
                        style = typography.headlineScreen,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DailyBonusHeaderChip(
                            claimedCount = uiState.dailyBonusCount,
                            dailyCap = uiState.dailyBonusCap,
                            onClick = { showBonusInfoDialog = true }
                        )
                        CoinBadge(
                            balance = coinBalance,
                            onClick = onCoinClick
                        )
                    }
                }
            }

            // Scrollable list with Filters (ALL/ACTIVE/DONE + Tag chips) as first header item
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
                contentPadding = PaddingValues(
                    start = spacing.lg,
                    end = spacing.lg,
                    top = 4.dp,
                    bottom = 88.dp
                )
            ) {
                item(key = "tasks_filters", contentType = "tasks_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PurrSegmentedTabs(
                            tabs = TASK_STATUS_TAB_LABELS,
                            selectedIndex = TASK_STATUS_FILTERS
                                .indexOf(uiState.selectedStatusFilter)
                                .coerceAtLeast(0),
                            onSelect = { idx ->
                                onEvent(TasksUiEvent.SelectStatusFilter(TASK_STATUS_FILTERS[idx]))
                            }
                        )

                        if (uiState.tags.isNotEmpty()) {
                            TagFilterRow(
                                tags = uiState.tags,
                                selectedTagId = uiState.selectedTagId,
                                onSelectTag = { tagId ->
                                    onEvent(TasksUiEvent.SelectTagFilter(tagId))
                                }
                            )
                        }
                    }
                }

                val linkedTaskVisible = activeTimer?.linkedTaskId != null &&
                    uiState.tasks.any {
                        it.task.taskId == activeTimer.linkedTaskId && it.task.status != TaskStatus.COMPLETED
                    }
                if (activeTimer != null && !linkedTaskVisible) {
                    item(key = "active_timer_banner", contentType = "active_timer_banner") {
                        FreeFocusTimerBanner(
                            label = activeTimer.bannerTitle(),
                            formattedRemaining = activeTimer.formattedRemaining,
                            isExpiredPendingClaim = activeTimer.isExpiredPendingClaim,
                            onClick = onOpenActiveFocus
                        )
                    }
                }

                if (uiState.tasks.isEmpty()) {
                    item(key = "tasks_empty", contentType = "tasks_empty") {
                        TasksEmptyState(
                            hasAnyTasks = uiState.hasAnyTasksInDatabase,
                            onResetFilters = {
                                onEvent(TasksUiEvent.SelectStatusFilter(TaskFilter.ALL))
                                onEvent(TasksUiEvent.SelectTagFilter(null))
                            },
                            onAddTask = {
                                onEvent(TasksUiEvent.OpenCreateTaskModal)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp, bottom = 24.dp)
                        )
                    }
                } else {
                    items(
                        items = uiState.tasks,
                        key = { it.task.taskId },
                        contentType = { "task_card" }
                    ) { cardModel ->
                        val linkedTimer = activeTimer?.takeIf { it.isLinkedToTask(cardModel.task.taskId) }
                        TaskCard(
                            model = cardModel,
                            linkedTimer = linkedTimer,
                            onToggleCompletion = {
                                onEvent(TasksUiEvent.ToggleTaskCompletion(cardModel.task.taskId))
                            },
                            onEdit = {
                                onEvent(TasksUiEvent.OpenEditTaskModal(cardModel.task))
                            },
                            onFocus = {
                                onEvent(TasksUiEvent.RequestFocusTask(cardModel.task.taskId))
                            },
                            onOpenActiveFocus = onOpenActiveFocus,
                            isSelectionMode = uiState.isSelectionMode,
                            isSelected = cardModel.task.taskId in uiState.selectedTaskIds,
                            onLongPress = {
                                onEvent(TasksUiEvent.ToggleTaskSelection(cardModel.task.taskId))
                            },
                            onToggleSelection = {
                                onEvent(TasksUiEvent.ToggleTaskSelection(cardModel.task.taskId))
                            }
                        )
                    }
                }
            }
        }

        // Bottom-center "+" FAB — completely clear of right-aligned FOCUS column
        if (!uiState.isSelectionMode) {
            TasksNewTaskFab(
                onClick = { onEvent(TasksUiEvent.OpenCreateTaskModal) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = spacing.lg, end = spacing.lg, bottom = 74.dp)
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
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(PurrmodoroTheme.shapes.small)
                            .clickable(role = Role.Button) { snackbarData.performAction() }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = typography.labelBadge,
                            color = colors.primary
                        )
                    }
                }
            }
        }
    }

    if (showBonusInfoDialog) {
        DailyTaskBonusInfoDialog(
            claimedCount = uiState.dailyBonusCount,
            dailyCap = uiState.dailyBonusCap,
            onDismiss = { showBonusInfoDialog = false }
        )
    }

    if (uiState.isBatchTagDialogOpen) {
        BatchTagPickerDialog(
            selectedCount = uiState.selectedTaskIds.size,
            tags = uiState.tags,
            onSelectTag = { tagId -> onEvent(TasksUiEvent.ApplyBatchTag(tagId)) },
            onCreateNewTag = {
                onEvent(TasksUiEvent.DismissBatchTagDialog)
                onEvent(TasksUiEvent.OpenCreateTagEditor)
            },
            onDismiss = { onEvent(TasksUiEvent.DismissBatchTagDialog) }
        )
    }

    if (uiState.isBatchDeleteDialogOpen) {
        val activeId = if (uiState.activeTimerLink.isTimerActive) {
            uiState.activeTimerLink.linkedTaskId
        } else {
            null
        }
        val hasLockedActive = activeId != null && activeId in uiState.selectedTaskIds
        val deletableCount = if (hasLockedActive) {
            (uiState.selectedTaskIds.size - 1).coerceAtLeast(0)
        } else {
            uiState.selectedTaskIds.size
        }
        ConfirmBatchDeleteTasksDialog(
            deletableCount = deletableCount,
            hasLockedActiveTask = hasLockedActive,
            onConfirm = { onEvent(TasksUiEvent.ConfirmBatchDelete) },
            onDismiss = { onEvent(TasksUiEvent.DismissBatchDelete) }
        )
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
private fun DailyBonusHeaderChip(
    claimedCount: Int,
    dailyCap: Int,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.pill
    val ledgeHeight = 3.dp
    val isCapReached = claimedCount >= dailyCap
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "DailyBonusChipPress"
    )

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .semantics {
                contentDescription = "Daily Task Bonus $claimedCount of $dailyCap, tap for details"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .retroLedgeSurface(
                    shape = shape,
                    containerColor = if (isCapReached) colors.surfaceSubtle else colors.rarityLegendaryBg,
                    borderColor = colors.inkBorder,
                    ledgeColor = colors.surfaceLedge,
                    borderWidth = 1.5.dp,
                    ledgeHeight = ledgeHeight,
                    pressOffsetPx = { pressOffsetPxState.value }
                )
                .padding(bottom = ledgeHeight),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .graphicsLayer { translationY = pressOffsetPxState.value }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "★",
                    style = PurrmodoroTheme.typography.labelBadge,
                    color = if (isCapReached) colors.textSecondary else colors.accentCoin,
                    maxLines = 1
                )
                Text(
                    text = "$claimedCount/$dailyCap",
                    style = PurrmodoroTheme.typography.labelBadge,
                    color = if (isCapReached) colors.textSecondary else colors.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DailyTaskBonusInfoDialog(
    claimedCount: Int,
    dailyCap: Int,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val isCapReached = claimedCount >= dailyCap

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "★ TASK BONUS ($claimedCount/$dailyCap)",
                style = typography.titleCard,
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isCapReached) {
                        "You have claimed all $dailyCap/$dailyCap task completion bonuses for today. Resets at midnight!"
                    } else {
                        "Earn +${EconomyConfig.TASK_COMPLETION_BONUS_COINS} Fish Coins when you complete a task on time after focusing ≥${EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES}m on it."
                    },
                    style = typography.bodyRegular,
                    color = colors.textPrimary
                )
                Text(
                    text = "Up to $dailyCap bonus tasks per day (resets at local midnight).",
                    style = typography.bodyRegular,
                    color = colors.textSecondary
                )
            }
        },
        confirmButton = {
            PurrButton(onClick = onDismiss, variant = PurrButtonVariant.Primary) {
                Text("GOT IT", style = typography.labelBadge)
            }
        }
    )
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
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.inkBorder else colors.border,
                shape = shape
            )
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (parsedColor != null && !selected) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(parsedColor)
            )
        }
        Text(
            text = label,
            style = PurrmodoroTheme.typography.bodySmallBold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TasksNewTaskFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.large
    val ledgeHeight = 4.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "TasksNewTaskFabPressOffset"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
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
            style = PurrmodoroTheme.typography.buttonLabel,
            color = colors.onPrimary,
            maxLines = 1,
            modifier = Modifier
                .graphicsLayer { translationY = pressOffsetPxState.value }
                .padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun TasksEmptyState(
    hasAnyTasks: Boolean,
    onResetFilters: () -> Unit,
    onAddTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val idleSpec = CatCatalog.animationFor(catId = 1, pose = CatPose.IDLE_SIT)

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            if (!hasAnyTasks && idleSpec != null) {
                CatSprite(
                    spec = idleSpec,
                    size = 72.dp,
                    isSick = false,
                    showSickOverlay = false
                )
            }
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
            Spacer(modifier = Modifier.height(4.dp))
            if (hasAnyTasks) {
                PurrButton(
                    onClick = onResetFilters,
                    variant = PurrButtonVariant.Outline
                ) {
                    Text("RESET FILTERS")
                }
            } else {
                PurrButton(
                    onClick = onAddTask,
                    variant = PurrButtonVariant.Primary
                ) {
                    Text("ADD TASK")
                }
            }
        }
    }
}

@Composable
private fun SelectionActionBar(
    selectedCount: Int,
    allVisibleSelected: Boolean,
    onClear: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBatchTag: () -> Unit,
    onBatchDelete: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(shapes.small)
                    .clickable(role = Role.Button, onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "×",
                    style = typography.headlineScreen,
                    color = colors.textPrimary
                )
            }
            Text(
                text = "$selectedCount SEL",
                style = typography.headlineScreen,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SelectionActionPill(
                label = if (allVisibleSelected) "NONE" else "ALL",
                containerColor = colors.surfaceSubtle,
                contentColor = colors.textPrimary,
                onClick = onToggleSelectAll
            )
            SelectionActionPill(
                label = "TAG",
                containerColor = colors.surface,
                contentColor = colors.textPrimary,
                onClick = onBatchTag
            )
            SelectionActionPill(
                label = "DEL",
                containerColor = colors.errorSick,
                contentColor = colors.onPrimary,
                onClick = onBatchDelete
            )
        }
    }
}

@Composable
private fun SelectionActionPill(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shape = PurrmodoroTheme.shapes.small
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .retroLedgeSurface(
                shape = shape,
                containerColor = containerColor,
                borderColor = colors.inkBorder,
                ledgeColor = colors.surfaceLedge,
                borderWidth = 1.5.dp,
                ledgeHeight = 2.dp
            )
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = typography.labelBadge,
            color = contentColor,
            maxLines = 1
        )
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
