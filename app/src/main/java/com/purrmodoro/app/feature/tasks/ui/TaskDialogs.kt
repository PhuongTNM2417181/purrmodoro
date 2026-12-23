package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.domain.model.Tag
import com.purrmodoro.app.domain.model.TagColorPalette
import com.purrmodoro.app.domain.model.TaskItem
import com.purrmodoro.app.domain.model.TaskValidationError
import com.purrmodoro.app.feature.tasks.viewmodel.TagEditorDraft
import com.purrmodoro.app.feature.tasks.viewmodel.TasksUiEvent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditTagDialog(
    draft: TagEditorDraft,
    onEvent: (TasksUiEvent) -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val previewBg = TagColorUtils.parseTagHexColor(draft.colorHex) ?: colors.surfaceSubtle
    val previewFg = TagColorUtils.contrastingTagTextColor(previewBg, colors.surface)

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
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onEvent(TasksUiEvent.UpdateTagDraft(name = it)) },
                    label = { Text("Tag Name (1-30)", style = typography.bodyRegular) },
                    placeholder = { Text("e.g., Thesis", style = typography.bodyRegular) },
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
                text = "Delete \"${task.title}\"? Your past Focus sessions and Fish Coins will be preserved.",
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
fun BatchTagPickerDialog(
    selectedCount: Int,
    tags: List<Tag>,
    onSelectTag: (Long?) -> Unit,
    onCreateNewTag: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Set Tag ($selectedCount)",
                style = typography.headlineScreen,
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BatchTagOptionRow(
                    label = "No Tag",
                    colorHex = null,
                    onClick = { onSelectTag(null) }
                )
                tags.forEach { tag ->
                    BatchTagOptionRow(
                        label = tag.name,
                        colorHex = tag.customColorHex,
                        onClick = { onSelectTag(tag.tagId) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateNewTag) {
                Text("NEW TAG", style = typography.labelBadge, color = colors.primary)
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
private fun BatchTagOptionRow(
    label: String,
    colorHex: String?,
    onClick: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val parsedColor = colorHex?.let { TagColorUtils.parseTagHexColor(it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(PurrmodoroTheme.shapes.small)
            .background(colors.surfaceSubtle)
            .border(1.5.dp, colors.border, PurrmodoroTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (parsedColor != null) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(parsedColor)
                    .border(1.dp, colors.inkBorder, CircleShape)
            )
        }
        Text(
            text = label,
            style = typography.bodyRegular,
            color = colors.textPrimary
        )
    }
}

@Composable
fun ConfirmBatchDeleteTasksDialog(
    deletableCount: Int,
    hasLockedActiveTask: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val noun = if (deletableCount == 1) "task" else "tasks"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Delete $deletableCount $noun?",
                style = typography.headlineScreen,
                color = colors.errorSick
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "This action cannot be undone. Your past Focus sessions and Fish Coins will be preserved.",
                    style = typography.bodyRegular,
                    color = colors.textPrimary
                )
                if (hasLockedActiveTask) {
                    Text(
                        text = "1 task currently linked to an active Focus session will be skipped.",
                        style = typography.bodySmallBold,
                        color = colors.errorSick
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("DELETE ($deletableCount)", style = typography.labelBadge, color = colors.errorSick)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", style = typography.labelBadge, color = colors.textSecondary)
            }
        }
    )
}
