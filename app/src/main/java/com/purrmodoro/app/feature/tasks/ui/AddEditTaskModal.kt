package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.core.ui.components.PurrSegmentedTabs
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TagColorPalette
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskValidationError
import com.purrmodoro.app.domain.tasks.LocalDateResolver
import com.purrmodoro.app.feature.tasks.viewmodel.TagEditorDraft
import com.purrmodoro.app.feature.tasks.viewmodel.TaskEditorDraft
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEvent
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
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
        PurrCard(
            emphasized = true,
            containerColor = colors.surface,
            contentPadding = PaddingValues(spacing.lg),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.xl)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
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
                    TextButton(onClick = { onEvent(TasksUiEvent.DismissTaskModal) }) {
                        Text(
                            text = "CLOSE",
                            style = typography.labelBadge,
                            color = colors.textSecondary
                        )
                    }
                }

                // Title input
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = { onEvent(TasksUiEvent.UpdateTaskDraft(title = it)) },
                        label = { Text("Task Title", style = typography.bodyRegular) },
                        placeholder = { Text("e.g., Ôn tập giải thuật", style = typography.bodyRegular) },
                        isError = draft.titleError != null,
                        singleLine = false,
                        maxLines = 3,
                        textStyle = typography.bodyRegular.copy(color = colors.textPrimary),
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
                        color = colors.textSecondary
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
                        color = colors.textSecondary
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
                            color = colors.textSecondary
                        )
                        TextButton(onClick = { onEvent(TasksUiEvent.OpenCreateTagEditor) }) {
                            Text(
                                text = "+ NEW TAG",
                                style = typography.labelBadge,
                                color = colors.primary
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            TextButton(onClick = { onEvent(TasksUiEvent.OpenEditTagEditor(selectedTag)) }) {
                                Text("EDIT", style = typography.labelBadge, color = colors.primary)
                            }
                            TextButton(onClick = { onEvent(TasksUiEvent.RequestDeleteTag(selectedTag)) }) {
                                Text("DELETE", style = typography.labelBadge, color = colors.errorSick)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (editingTask != null) {
                        CompactTaskActionButton(
                            label = "DELETE",
                            containerColor = colors.errorSick,
                            contentColor = colors.onPrimary,
                            onClick = { onEvent(TasksUiEvent.RequestDeleteTask(editingTask)) }
                        )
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
            PurrCard(
                emphasized = true,
                containerColor = colors.surface,
                contentPadding = PaddingValues(spacing.lg),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditTagDialog(
    draft: TagEditorDraft,
    onEvent: (TasksUiEvent) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val previewBg = TagColorUtils.parseTagHexColor(draft.colorHex) ?: colors.surfaceSubtle
    val previewFg = TagColorUtils.contrastingTagTextColor(previewBg)

    AlertDialog(
        onDismissRequest = { onEvent(TasksUiEvent.DismissTagEditor) },
        containerColor = colors.surface,
        title = {
            Text(
                text = if (draft.editingTagId == null) "NEW TAG" else "EDIT TAG",
                style = typography.headlineScreen,
                color = colors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onEvent(TasksUiEvent.UpdateTagDraft(name = it)) },
                    label = { Text("Tag Name (1-30)", style = typography.bodyRegular) },
                    placeholder = { Text("e.g., Đồ án tốt nghiệp", style = typography.bodyRegular) },
                    singleLine = true,
                    isError = draft.error != null && draft.error !is TaskValidationError.InvalidTagColorHex,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "COLOR SWATCHES",
                    style = typography.labelBadge,
                    color = colors.textSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TagColorPalette.swatches.forEach { hex ->
                        val swatchColor = TagColorUtils.parseTagHexColor(hex) ?: colors.primary
                        val isSelected = draft.colorHex.trim().equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 3.dp else 1.5.dp,
                                    color = if (isSelected) colors.inkBorder else colors.border,
                                    shape = CircleShape
                                )
                                .clickable(role = Role.RadioButton) {
                                    onEvent(TasksUiEvent.UpdateTagDraft(colorHex = hex))
                                }
                        )
                    }
                }

                OutlinedTextField(
                    value = draft.colorHex,
                    onValueChange = { onEvent(TasksUiEvent.UpdateTagDraft(colorHex = it)) },
                    label = { Text("Custom Hex (#RRGGBB)", style = typography.bodyRegular) },
                    singleLine = true,
                    isError = draft.error is TaskValidationError.InvalidTagColorHex,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Preview:",
                        style = typography.bodyRegular,
                        color = colors.textSecondary
                    )
                    TaskMetaBadge(
                        text = draft.name.trim().ifEmpty { "Tag Preview" },
                        containerColor = previewBg,
                        contentColor = previewFg,
                        borderColor = colors.inkBorder
                    )
                }

                draft.error?.let { error ->
                    Text(
                        text = error.toDisplayMessage(),
                        style = typography.bodyRegular,
                        color = colors.errorSick
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(TasksUiEvent.SaveTagDraft) }) {
                Text("SAVE", style = typography.labelBadge, color = colors.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(TasksUiEvent.DismissTagEditor) }) {
                Text("CANCEL", style = typography.labelBadge, color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun ConfirmDeleteTaskDialog(
    task: TaskItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Delete Task?",
                style = typography.headlineScreen,
                color = colors.textPrimary
            )
        },
        text = {
            Text(
                text = "Delete \"${task.title}\"? Your past Focus sessions will stay in Free Focus history and your Fish Coins are kept.",
                style = typography.bodyRegular,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("DELETE", style = typography.labelBadge, color = colors.errorSick)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", style = typography.labelBadge, color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun ConfirmDeleteTagDialog(
    tag: Tag,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Delete Tag?",
                style = typography.headlineScreen,
                color = colors.textPrimary
            )
        },
        text = {
            Text(
                text = "Delete tag \"${tag.name}\"? Linked tasks will stay intact without a tag.",
                style = typography.bodyRegular,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("DELETE", style = typography.labelBadge, color = colors.errorSick)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", style = typography.labelBadge, color = colors.textSecondary)
            }
        }
    )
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
            style = PurrmodoroTheme.typography.labelBadge,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun TaskValidationError.toDisplayMessage(): String = when (this) {
    TaskValidationError.BlankTitle -> "Title cannot be empty."
    is TaskValidationError.TitleTooLong -> "Title must be at most $max characters."
    TaskValidationError.PastDeadline -> "Deadline must be in the future."
    TaskValidationError.BlankTagName -> "Tag name cannot be empty."
    is TaskValidationError.TagNameTooLong -> "Tag name must be at most $max characters."
    TaskValidationError.DuplicateTagName -> "A tag with this name already exists."
    TaskValidationError.InvalidTagColorHex -> "Use a valid hex color like #C85A32."
}

@Composable
private fun PurrDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val spacing = PurrmodoroTheme.spacing
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }

    var selectedDate by remember(initialDate) { mutableStateOf(initialDate) }
    var displayedMonthStart by remember(initialDate) {
        mutableStateOf(LocalDate(initialDate.year, initialDate.monthNumber, 1))
    }

    val daysInMonth = remember(displayedMonthStart) {
        val nextMonth = displayedMonthStart.plus(DatePeriod(months = 1))
        displayedMonthStart.daysUntil(nextMonth)
    }
    val leadingBlanks = displayedMonthStart.dayOfWeek.ordinal // Monday = 0 .. Sunday = 6
    val totalCells = leadingBlanks + daysInMonth
    val rows = (totalCells + 6) / 7
    val weekdayLabels = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
    val monthNames = listOf(
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
        "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        PurrCard(
            emphasized = true,
            containerColor = colors.surface,
            contentPadding = PaddingValues(spacing.lg),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                // Header: selected date summary
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "SELECT DEADLINE DATE",
                        style = typography.labelBadge,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "${monthNames[selectedDate.monthNumber - 1]} ${selectedDate.dayOfMonth}, ${selectedDate.year}",
                        style = typography.headlineScreen,
                        color = colors.textPrimary
                    )
                }

                // Quick shortcuts: Today / Tomorrow
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tomorrow = today.plus(DatePeriod(days = 1))
                    QuickDateChip(
                        label = "TODAY",
                        selected = selectedDate == today,
                        onClick = {
                            selectedDate = today
                            displayedMonthStart = LocalDate(today.year, today.monthNumber, 1)
                        }
                    )
                    QuickDateChip(
                        label = "TOMORROW",
                        selected = selectedDate == tomorrow,
                        onClick = {
                            selectedDate = tomorrow
                            displayedMonthStart = LocalDate(tomorrow.year, tomorrow.monthNumber, 1)
                        }
                    )
                }

                // Month navigation bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MonthNavButton(
                        symbol = "<",
                        onClick = {
                            displayedMonthStart = displayedMonthStart.minus(DatePeriod(months = 1))
                        }
                    )
                    Text(
                        text = "${monthNames[displayedMonthStart.monthNumber - 1]} ${displayedMonthStart.year}",
                        style = typography.buttonLabel,
                        color = colors.textPrimary
                    )
                    MonthNavButton(
                        symbol = ">",
                        onClick = {
                            displayedMonthStart = displayedMonthStart.plus(DatePeriod(months = 1))
                        }
                    )
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayLabels.forEach { day ->
                        Text(
                            text = day,
                            style = typography.labelBadge,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Fixed 7-column calendar grid (zero pager / zero overlap)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIndex in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (colIndex in 0 until 7) {
                                val cellIndex = rowIndex * 7 + colIndex
                                val dayOfMonth = cellIndex - leadingBlanks + 1
                                if (dayOfMonth in 1..daysInMonth) {
                                    val cellDate = LocalDate(
                                        displayedMonthStart.year,
                                        displayedMonthStart.monthNumber,
                                        dayOfMonth
                                    )
                                    val isSelected = cellDate == selectedDate
                                    val isToday = cellDate == today
                                    val isPast = cellDate < today

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) colors.primary else colors.surface
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(1.5.dp, colors.primary, CircleShape)
                                                } else if (isSelected) {
                                                    Modifier.border(1.5.dp, colors.inkBorder, CircleShape)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable(
                                                enabled = !isPast,
                                                role = Role.Button
                                            ) {
                                                selectedDate = cellDate
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayOfMonth.toString(),
                                            style = typography.bodyRegular,
                                            color = when {
                                                isSelected -> colors.onPrimary
                                                isPast -> colors.textSecondary.copy(alpha = 0.4f)
                                                else -> colors.textPrimary
                                            },
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Dialog actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", style = typography.labelBadge, color = colors.textSecondary)
                    }
                    TextButton(onClick = { onConfirm(selectedDate) }) {
                        Text("OK", style = typography.labelBadge, color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDateChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.pill
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) colors.primary else colors.surfaceSubtle)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.inkBorder else colors.border,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = PurrmodoroTheme.typography.labelBadge,
            color = if (selected) colors.onPrimary else colors.textPrimary
        )
    }
}

@Composable
private fun MonthNavButton(
    symbol: String,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.small
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(colors.surfaceSubtle)
            .border(1.5.dp, colors.inkBorder, shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = PurrmodoroTheme.typography.buttonLabel,
            color = colors.textPrimary
        )
    }
}
