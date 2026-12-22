package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskValidationError
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.feature.tasks.viewmodel.TaskEditorDraft
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEvent
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditTaskModal(
    draft: TaskEditorDraft,
    tags: List<Tag>,
    editingTask: TaskItem?,
    localDateResolver: LocalDateResolver,
    onEvent: (TasksUiEvent) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val spacing = PurrmodoroTheme.spacing
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { onEvent(TasksUiEvent.DismissTaskModal) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.xl)
                .retroLedgeSurface(
                    shape = PurrmodoroTheme.shapes.medium,
                    containerColor = colors.surface,
                    borderColor = colors.inkBorder,
                    ledgeColor = colors.surfaceLedge,
                    borderWidth = 2.dp,
                    ledgeHeight = 3.dp
                )
                .padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.lg + 3.dp)
                .heightIn(max = 580.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (draft.editingTaskId == null) "NEW TASK" else "EDIT TASK",
                    style = typography.headlineScreen,
                    color = colors.textPrimary
                )
                IconButton(onClick = { onEvent(TasksUiEvent.DismissTaskModal) }) {
                    CloseModalIcon(
                        size = 18.dp,
                        tint = colors.textSecondary,
                        modifier = Modifier.semantics { contentDescription = "Close" }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                // Title input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TASK TITLE",
                        style = typography.labelBadge,
                        color = colors.textPrimary
                    )
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { onEvent(TasksUiEvent.UpdateTaskDraft(title = it)) },
                        placeholder = { Text("e.g., Review algorithms", style = typography.bodyRegular) },
                        isError = draft.titleError != null,
                        singleLine = false,
                        maxLines = 3,
                        textStyle = typography.titleCard.copy(color = colors.textPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = draft.titleError?.toDisplayMessage().orEmpty(),
                            style = typography.bodyRegular,
                            color = colors.errorSick
                        )
                        Text(
                            text = "${draft.title.trim().length}/120",
                            style = typography.labelBadge,
                            color = colors.textSecondary
                        )
                    }
                }

                // Priority selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "PRIORITY",
                        style = typography.labelBadge,
                        color = colors.textPrimary
                    )
                    val priorityOrder = listOf(TaskPriority.LOW, TaskPriority.MEDIUM, TaskPriority.HIGH)
                    PurrSegmentedTabs(
                        tabs = listOf("LOW", "MEDIUM", "HIGH"),
                        selectedIndex = priorityOrder.indexOf(draft.priority).coerceAtLeast(0),
                        onSelect = { idx ->
                            onEvent(TasksUiEvent.UpdateTaskDraft(priority = priorityOrder[idx]))
                        }
                    )
                }

                // Deadline picker (Date + optional HH:mm)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "DEADLINE (OPTIONAL)",
                        style = typography.labelBadge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = draft.deadlineEpochMs?.let { formatDeadlineFull(it) } ?: "No deadline",
                        style = typography.bodyRegular,
                        color = if (draft.deadlineError != null) colors.errorSick else colors.textPrimary
                    )
                    draft.deadlineError?.let { error ->
                        Text(
                            text = error.toDisplayMessage(),
                            style = typography.bodyRegular,
                            color = colors.errorSick
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CompactTaskActionButton(
                            label = if (draft.deadlineEpochMs == null) "SET DATE" else "CHANGE DATE",
                            containerColor = colors.surfaceSubtle,
                            contentColor = colors.textPrimary,
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                showDatePicker = true
                            }
                        )
                        if (draft.deadlineEpochMs != null) {
                            CompactTaskActionButton(
                                label = "SET TIME",
                                containerColor = colors.surfaceSubtle,
                                contentColor = colors.textPrimary,
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    showTimePicker = true
                                }
                            )
                            CompactTaskActionButton(
                                label = "CLEAR",
                                containerColor = colors.surfaceSubtle,
                                contentColor = colors.errorSick,
                                onClick = { onEvent(TasksUiEvent.UpdateTaskDraft(clearDeadline = true)) }
                            )
                        }
                    }
                }

                // Inline Tag picker & manager
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TAG (OPTIONAL)",
                            style = typography.labelBadge,
                            color = colors.textPrimary
                        )
                        TextButton(onClick = { onEvent(TasksUiEvent.OpenCreateTagEditor) }) {
                            Text(
                                text = "+ NEW TAG",
                                style = typography.labelBadge,
                                color = colors.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TagSelectablePill(
                            label = "No Tag",
                            selected = draft.selectedTagId == null,
                            customHex = null,
                            onClick = { onEvent(TasksUiEvent.UpdateTaskDraft(clearTag = true)) }
                        )
                        tags.forEach { tag ->
                            TagSelectablePill(
                                label = tag.name,
                                selected = draft.selectedTagId == tag.tagId,
                                customHex = tag.customColorHex,
                                onClick = { onEvent(TasksUiEvent.UpdateTaskDraft(tagId = tag.tagId)) }
                            )
                        }
                    }

                    val selectedTag = tags.firstOrNull { it.tagId == draft.selectedTagId }
                    if (selectedTag != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Manage \"${selectedTag.name}\":",
                                style = typography.bodyRegular,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onEvent(TasksUiEvent.OpenEditTagEditor(selectedTag)) }) {
                                PencilIcon(
                                    size = 18.dp,
                                    tint = colors.primary,
                                    modifier = Modifier.semantics { contentDescription = "Edit tag" }
                                )
                            }
                            IconButton(onClick = { onEvent(TasksUiEvent.RequestDeleteTag(selectedTag)) }) {
                                TrashIcon(
                                    size = 18.dp,
                                    tint = colors.errorSick,
                                    modifier = Modifier.semantics { contentDescription = "Delete tag" }
                                )
                            }
                        }
                    }
                }
            }

            // Pinned footer actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (editingTask != null) {
                    val deleteLedgeHeight = 4.dp
                    val deleteInteractionSource = remember { MutableInteractionSource() }
                    val isDeletePressed by deleteInteractionSource.collectIsPressedAsState()
                    val deleteTargetPressPx = with(LocalDensity.current) {
                        if (isDeletePressed) (deleteLedgeHeight - 1.dp).toPx() else 0f
                    }
                    val deletePressOffsetPxState = animateFloatAsState(
                        targetValue = deleteTargetPressPx,
                        animationSpec = tween(durationMillis = 60),
                        label = "DeleteTaskButtonPressOffset"
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { contentDescription = "Delete task" }
                            .clickable(
                                interactionSource = deleteInteractionSource,
                                indication = null,
                                role = Role.Button
                            ) {
                                onEvent(TasksUiEvent.RequestDeleteTask(editingTask))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .retroLedgeSurface(
                                    shape = PurrmodoroTheme.shapes.small,
                                    containerColor = colors.errorSick,
                                    borderColor = colors.inkBorder,
                                    ledgeColor = colors.surfaceLedge,
                                    borderWidth = 2.dp,
                                    ledgeHeight = deleteLedgeHeight,
                                    pressOffsetPx = { deletePressOffsetPxState.value }
                                )
                                .padding(bottom = deleteLedgeHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .graphicsLayer { translationY = deletePressOffsetPxState.value }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TrashIcon(size = 18.dp, tint = colors.onPrimary)
                            }
                        }
                    }
                }
                PurrButton(
                    onClick = { onEvent(TasksUiEvent.DismissTaskModal) },
                    variant = PurrButtonVariant.Outline,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Text("CANCEL", style = typography.labelBadge)
                }
                PurrButton(
                    onClick = { onEvent(TasksUiEvent.SaveTaskDraft) },
                    variant = PurrButtonVariant.Primary,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Text("SAVE", style = typography.labelBadge)
                }
            }
        }
    }

    if (showDatePicker) {
        val tz = TimeZone.currentSystemDefault()
        val initialDate = draft.deadlineEpochMs?.let {
            Instant.fromEpochMilliseconds(it).toLocalDateTime(tz).date
        } ?: Clock.System.todayIn(tz)

        PurrDatePickerDialog(
            initialDate = initialDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { pickedDate ->
                val endOfDayMs = localDateResolver.endOfLocalDayEpochMs(
                    year = pickedDate.year,
                    monthNumber = pickedDate.monthNumber,
                    dayOfMonth = pickedDate.dayOfMonth
                )
                onEvent(TasksUiEvent.UpdateTaskDraft(deadlineEpochMs = endOfDayMs))
                showDatePicker = false
            }
        )
    }

    if (showTimePicker && draft.deadlineEpochMs != null) {
        val currentDt = Instant.fromEpochMilliseconds(draft.deadlineEpochMs)
            .toLocalDateTime(TimeZone.currentSystemDefault())
        val timePickerState = rememberTimePickerState(
            initialHour = currentDt.hour,
            initialMinute = currentDt.minute,
            is24Hour = true
        )
        Dialog(
            onDismissRequest = { showTimePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg)
                    .retroLedgeSurface(
                        shape = PurrmodoroTheme.shapes.medium,
                        containerColor = colors.surface,
                        borderColor = colors.inkBorder,
                        ledgeColor = colors.surfaceLedge,
                        borderWidth = 2.dp,
                        ledgeHeight = 3.dp
                    )
                    .padding(start = spacing.lg, end = spacing.lg, top = spacing.lg, bottom = spacing.lg + 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                Text(
                    text = "SET DEADLINE TIME",
                    style = typography.headlineScreen,
                    color = colors.textPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
                TimePicker(
                    state = timePickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = colors.surfaceSubtle,
                        selectorColor = colors.primary,
                        containerColor = colors.surface,
                        periodSelectorBorderColor = colors.inkBorder,
                        clockDialSelectedContentColor = colors.onPrimary,
                        clockDialUnselectedContentColor = colors.textPrimary,
                        periodSelectorSelectedContainerColor = colors.primary,
                        periodSelectorUnselectedContainerColor = colors.surfaceSubtle,
                        periodSelectorSelectedContentColor = colors.onPrimary,
                        periodSelectorUnselectedContentColor = colors.textPrimary,
                        timeSelectorSelectedContainerColor = colors.primary,
                        timeSelectorUnselectedContainerColor = colors.surfaceSubtle,
                        timeSelectorSelectedContentColor = colors.onPrimary,
                        timeSelectorUnselectedContentColor = colors.textPrimary
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = { showTimePicker = false }) {
                        Text("CANCEL", style = typography.labelBadge, color = colors.textSecondary)
                    }
                    TextButton(
                        onClick = {
                            val updatedEpochMs = localDateResolver.atLocalTimeEpochMs(
                                year = currentDt.year,
                                monthNumber = currentDt.monthNumber,
                                dayOfMonth = currentDt.dayOfMonth,
                                hour = timePickerState.hour,
                                minute = timePickerState.minute
                            )
                            onEvent(TasksUiEvent.UpdateTaskDraft(deadlineEpochMs = updatedEpochMs))
                            showTimePicker = false
                        }
                    ) {
                        Text("OK", style = typography.labelBadge, color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TagSelectablePill(
    label: String,
    selected: Boolean,
    customHex: String?,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.pill
    val parsedColor = customHex?.let(TagColorUtils::parseTagHexColor)
    val bgColor = when {
        selected && parsedColor != null -> parsedColor
        selected -> colors.primary
        else -> colors.surfaceSubtle
    }
    val fgColor = when {
        selected && parsedColor != null -> TagColorUtils.contrastingTagTextColor(parsedColor)
        selected -> colors.onPrimary
        else -> colors.textPrimary
    }

    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.inkBorder else colors.border,
                shape = shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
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
            style = PurrmodoroTheme.typography.bodySmallBold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun TaskValidationError.toDisplayMessage(): String = when (this) {
    TaskValidationError.BlankTitle -> "Title cannot be empty."
    is TaskValidationError.TitleTooLong -> "Title must be at most $max characters."
    TaskValidationError.PastDeadline -> "Deadline must be in the future."
    TaskValidationError.BlankTagName -> "Tag name cannot be empty."
    is TaskValidationError.TagNameTooLong -> "Tag name must be at most $max characters."
    TaskValidationError.DuplicateTagName -> "A tag with this name already exists."
    TaskValidationError.InvalidTagColorHex -> "Use a valid hex color like #C85A32."
}
