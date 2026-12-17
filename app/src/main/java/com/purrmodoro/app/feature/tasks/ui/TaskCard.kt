package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.feature.tasks.viewmodel.TaskCardUiModel
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCard(
    model: TaskCardUiModel,
    onToggleCompletion: () -> Unit,
    onEdit: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val spacing = PurrmodoroTheme.spacing
    val task = model.task
    val isCompleted = task.status == TaskStatus.COMPLETED

    PurrCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onEdit),
        emphasized = !isCompleted,
        active = model.isLockedByActiveTimer,
        containerColor = if (isCompleted) colors.surfaceSubtle else colors.surface,
        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(role = Role.Checkbox, onClick = onToggleCompletion),
                contentAlignment = Alignment.Center
            ) {
                Checkbox(
                    checked = isCompleted,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.secondary,
                        uncheckedColor = colors.inkBorder,
                        checkmarkColor = colors.onPrimary
                    )
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = task.title,
                    style = typography.titleCard.copy(
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isCompleted) colors.textSecondary else colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    task.tag?.let { tag ->
                        val bg = TagColorUtils.parseTagHexColor(tag.customColorHex)
                            ?: colors.surfaceSubtle
                        val fg = TagColorUtils.contrastingTagTextColor(bg)
                        TaskMetaBadge(
                            text = tag.name,
                            containerColor = bg,
                            contentColor = fg,
                            borderColor = colors.inkBorder
                        )
                    }

                    val priorityColor = when (task.priority) {
                        TaskPriority.HIGH -> colors.errorSick
                        TaskPriority.MEDIUM -> colors.hudStreak
                        TaskPriority.LOW -> colors.secondary
                    }
                    TaskMetaBadge(
                        text = task.priority.name,
                        containerColor = priorityColor.copy(alpha = 0.16f),
                        contentColor = priorityColor,
                        borderColor = priorityColor
                    )

                    if (model.isOverdue) {
                        TaskMetaBadge(
                            text = "OVERDUE",
                            containerColor = colors.errorSick,
                            contentColor = colors.onPrimary,
                            borderColor = colors.inkBorder
                        )
                    }

                    task.deadlineEpochMs?.let { deadlineMs ->
                        TaskMetaBadge(
                            text = formatDeadlineShort(deadlineMs),
                            containerColor = if (model.isOverdue) {
                                colors.errorSick.copy(alpha = 0.14f)
                            } else {
                                colors.surfaceSubtle
                            },
                            contentColor = if (model.isOverdue) {
                                colors.errorSick
                            } else {
                                colors.textSecondary
                            },
                            borderColor = if (model.isOverdue) colors.errorSick else colors.border
                        )
                    }

                    if (model.isLockedByActiveTimer) {
                        TaskMetaBadge(
                            text = "FOCUSING",
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            borderColor = colors.inkBorder
                        )
                    }
                }

                val statusColor = when {
                    isCompleted -> colors.textSecondary
                    model.isOverdue -> colors.errorSick
                    model.isFocusReady -> colors.secondary
                    else -> colors.textSecondary
                }
                Text(
                    text = model.bonusStatusText,
                    style = typography.bodyRegular,
                    color = statusColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isCompleted) {
                CompactTaskActionButton(
                    label = if (model.isLockedByActiveTimer) "OPEN" else "FOCUS",
                    containerColor = if (model.isLockedByActiveTimer) {
                        colors.secondary
                    } else {
                        colors.primary
                    },
                    contentColor = colors.onPrimary,
                    onClick = onFocus,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun CompactTaskActionButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.small
    val ledgeHeight = 3.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) (ledgeHeight - 1.dp) else 0.dp,
        animationSpec = tween(durationMillis = 60),
        label = "CompactTaskActionPressOffset"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
                .width(IntrinsicSize.Max)
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = ledgeHeight)
                    .clip(shape)
                    .background(colors.surfaceLedge)
            )
            Box(
                modifier = Modifier
                    .padding(bottom = ledgeHeight)
                    .offset(y = pressOffset)
                    .clip(shape)
                    .background(containerColor)
                    .border(width = 1.5.dp, color = colors.inkBorder, shape = shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = PurrmodoroTheme.typography.labelBadge,
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun TaskMetaBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val shape = PurrmodoroTheme.shapes.small
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = PurrmodoroTheme.typography.labelBadge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun formatDeadlineShort(epochMs: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMs)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    val day = dt.dayOfMonth.toString().padStart(2, '0')
    val month = dt.monthNumber.toString().padStart(2, '0')
    val hour = dt.hour.toString().padStart(2, '0')
    val minute = dt.minute.toString().padStart(2, '0')
    return "$day/$month $hour:$minute"
}

internal fun formatDeadlineFull(epochMs: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMs)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    val day = dt.dayOfMonth.toString().padStart(2, '0')
    val month = dt.monthNumber.toString().padStart(2, '0')
    val hour = dt.hour.toString().padStart(2, '0')
    val minute = dt.minute.toString().padStart(2, '0')
    return "$day/$month/${dt.year} · $hour:$minute"
}
