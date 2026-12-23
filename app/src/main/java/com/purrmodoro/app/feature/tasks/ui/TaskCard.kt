package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.navigation.ActiveTimerBannerState
import com.purrmodoro.app.core.navigation.ActiveTimerStatus
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.TagColorUtils
import com.purrmodoro.app.core.ui.components.InlineTaskTimerPill
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.TaskPriority
import com.purrmodoro.app.domain.model.TaskStatus
import com.purrmodoro.app.feature.tasks.viewmodel.TaskCardUiModel
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun TaskCard(
    model: TaskCardUiModel,
    onToggleCompletion: () -> Unit,
    onEdit: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
    linkedTimer: ActiveTimerBannerState? = null,
    onOpenActiveFocus: () -> Unit = onFocus,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onLongPress: () -> Unit = {},
    onToggleSelection: () -> Unit = {}
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val spacing = PurrmodoroTheme.spacing
    val task = model.task
    val isCompleted = task.status == TaskStatus.COMPLETED
    val isActivelyLinked = model.isLockedByActiveTimer || linkedTimer != null

    val containerColor = when {
        isSelected -> colors.surfaceSubtle
        isCompleted -> colors.surfaceSubtle
        else -> colors.surface
    }
    val borderColor = when {
        isSelected -> colors.primary
        isActivelyLinked -> colors.primary
        !isCompleted -> colors.inkBorder
        else -> colors.border
    }
    val ledgeColor = when {
        isSelected -> colors.primary
        isActivelyLinked -> colors.primary
        !isCompleted -> colors.surfaceLedge
        else -> colors.border
    }
    val formattedDeadline = remember(task.deadlineEpochMs) {
        task.deadlineEpochMs?.let(::formatDeadlineShort)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .retroLedgeSurface(
                shape = PurrmodoroTheme.shapes.medium,
                containerColor = containerColor,
                borderColor = borderColor,
                ledgeColor = ledgeColor,
                borderWidth = if (!isCompleted || isActivelyLinked || isSelected) 2.dp else 1.5.dp,
                ledgeHeight = 3.dp
            )
            .combinedClickable(
                role = Role.Button,
                onClick = if (isSelectionMode) onToggleSelection else onEdit,
                onLongClick = onLongPress
            )
            .padding(start = spacing.xs, end = spacing.md, top = spacing.sm, bottom = spacing.sm + 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Checkbox,
                    onClick = if (isSelectionMode) onToggleSelection else onToggleCompletion
                ),
            contentAlignment = Alignment.Center
        ) {
            Checkbox(
                checked = if (isSelectionMode) isSelected else isCompleted,
                onCheckedChange = null,
                modifier = Modifier.graphicsLayer {
                    alpha = if (!isSelectionMode && isActivelyLinked && !isCompleted) 0.4f else 1f
                },
                colors = CheckboxDefaults.colors(
                    checkedColor = if (isSelectionMode) colors.primary else colors.secondary,
                    uncheckedColor = if (isSelectionMode) colors.inkBorder else if (isActivelyLinked) colors.border else colors.inkBorder,
                    checkmarkColor = colors.onPrimary
                )
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Line 1: Task Title
            Text(
                text = task.title,
                style = if (isCompleted) {
                    typography.titleCard.copy(textDecoration = TextDecoration.LineThrough)
                } else {
                    typography.titleCard
                },
                color = if (isCompleted) colors.textSecondary else colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Line 2: Only 1 pill type (Tag with subtle 1dp border) + frameless Priority / status text
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                task.tag?.let { tag ->
                    val (bg, fg) = remember(tag.customColorHex, colors.surfaceSubtle, colors.surface) {
                        val parsedBg = TagColorUtils.parseTagHexColor(tag.customColorHex)
                            ?: colors.surfaceSubtle
                        parsedBg to TagColorUtils.contrastingTagTextColor(parsedBg, colors.surface)
                    }
                    TaskMetaBadge(
                        text = tag.name,
                        containerColor = bg,
                        contentColor = fg,
                        borderColor = colors.inkBorder.copy(alpha = 0.25f),
                        modifier = Modifier.graphicsLayer {
                            alpha = if (isCompleted) 0.55f else 1f
                        }
                    )
                }

                val (prioritySymbol, priorityColor) = when (task.priority) {
                    TaskPriority.HIGH -> "▲" to colors.errorSick
                    TaskPriority.MEDIUM -> "●" to colors.hudStreak
                    TaskPriority.LOW -> "▼" to colors.secondary
                }
                Text(
                    text = "$prioritySymbol ${task.priority.name}",
                    style = typography.labelBadge,
                    color = if (isCompleted) colors.textSecondary else priorityColor,
                    maxLines = 1
                )

                if (isActivelyLinked) {
                    val (linkedLabel, linkedColor) = when {
                        linkedTimer?.isExpiredPendingClaim == true -> "FINISHED" to colors.hudStreak
                        linkedTimer?.status == ActiveTimerStatus.PAUSED -> "PAUSED" to colors.textSecondary
                        else -> "FOCUSING" to colors.primary
                    }
                    Text(
                        text = linkedLabel,
                        style = typography.labelBadge,
                        color = linkedColor,
                        maxLines = 1
                    )
                }
            }

            // Line 3 (optional): Frameless Deadline with tiny clock/alert icon
            if (formattedDeadline != null) {
                val isOverdueActive = model.isOverdue && !isCompleted
                val deadlineColor = if (isOverdueActive) colors.errorSick else colors.textSecondary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isOverdueActive) {
                        TinyAlertIcon(
                            size = 14.dp,
                            tint = colors.errorSick,
                            contentTint = colors.onPrimary
                        )
                    } else {
                        TinyClockIcon(size = 13.dp, tint = deadlineColor)
                    }
                    Text(
                        text = if (isOverdueActive) "$formattedDeadline · Overdue" else formattedDeadline,
                        style = if (isOverdueActive) typography.bodySmallBold else typography.bodySmall,
                        color = deadlineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Line 4: Focus progress / bonus readiness (always shown for ACTIVE tasks per FR-013, FR-021)
            if (!isCompleted && !isSelectionMode) {
                val targetMin = EconomyConfig.TASK_BONUS_MIN_FOCUS_MINUTES
                val bonusCoins = EconomyConfig.TASK_COMPLETION_BONUS_COINS
                val dailyCap = EconomyConfig.TASK_DAILY_BONUS_CAP
                val readinessText = when {
                    task.completionBonusClaimed -> "Bonus already claimed"
                    model.isOverdue -> "Overdue · +${bonusCoins}c bonus unavailable"
                    task.totalFocusedMinutes < targetMin ->
                        "${task.totalFocusedMinutes}/${targetMin}m to unlock +${bonusCoins}c"
                    !model.isFocusReady ->
                        "Focused ≥${targetMin}m · Daily bonus cap ($dailyCap/$dailyCap) reached"
                    else ->
                        "Focused ≥${targetMin}m · +${bonusCoins}c ready"
                }
                val progressTextColor = when {
                    task.completionBonusClaimed -> colors.textSecondary
                    model.isOverdue -> colors.errorSick
                    model.isFocusReady -> colors.secondary
                    else -> colors.textSecondary
                }
                val showProgressBar = !task.completionBonusClaimed && !model.isOverdue
                if (showProgressBar) {
                    val progressFillColor = if (model.isFocusReady) colors.secondary else colors.primary
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaskFocusProgressBar(
                            focusedMinutes = task.totalFocusedMinutes,
                            targetMinutes = targetMin,
                            fillColor = progressFillColor,
                            trackColor = colors.surfaceSubtle,
                            borderColor = colors.border,
                            modifier = Modifier
                                .width(56.dp)
                                .height(6.dp)
                        )
                        Text(
                            text = readinessText,
                            style = typography.bodySmallBold,
                            color = progressTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = readinessText,
                        style = typography.bodySmall,
                        color = progressTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (isCompleted && (task.completionBonusClaimed || task.totalFocusedMinutes > 0)) {
                Text(
                    text = if (task.completionBonusClaimed) {
                        "Bonus claimed (+${EconomyConfig.TASK_COMPLETION_BONUS_COINS}c)"
                    } else {
                        "${task.totalFocusedMinutes}m focused"
                    },
                    style = typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!isCompleted && !isSelectionMode) {
            if (linkedTimer != null) {
                InlineTaskTimerPill(
                    formattedRemaining = linkedTimer.formattedRemaining,
                    isPaused = linkedTimer.status == ActiveTimerStatus.PAUSED,
                    isExpiredPendingClaim = linkedTimer.isExpiredPendingClaim,
                    onClick = onOpenActiveFocus
                )
            } else {
                CompactTaskActionButton(
                    label = if (model.isLockedByActiveTimer) "OPEN" else "FOCUS",
                    containerColor = if (model.isLockedByActiveTimer) {
                        colors.secondary
                    } else {
                        colors.primary
                    },
                    contentColor = colors.onPrimary,
                    onClick = onFocus
                )
            }
        }
    }
}

@Composable
private fun TinyClockIcon(
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val strokePx = 1.4.dp.toPx()
        val radius = (this.size.minDimension - strokePx) / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            color = tint,
            radius = radius,
            center = center,
            style = Stroke(width = strokePx)
        )
        // Hour hand (up)
        drawLine(
            color = tint,
            start = center,
            end = Offset(center.x, center.y - radius * 0.52f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        // Minute hand (right)
        drawLine(
            color = tint,
            start = center,
            end = Offset(center.x + radius * 0.45f, center.y + radius * 0.15f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun TinyAlertIcon(
    size: Dp,
    tint: Color,
    contentTint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            color = tint,
            radius = radius,
            center = center
        )
        val strokePx = 1.6.dp.toPx()
        // Exclamation stem
        drawLine(
            color = contentTint,
            start = Offset(center.x, center.y - radius * 0.45f),
            end = Offset(center.x, center.y + radius * 0.12f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        // Exclamation dot
        drawCircle(
            color = contentTint,
            radius = strokePx * 0.55f,
            center = Offset(center.x, center.y + radius * 0.46f)
        )
    }
}

@Composable
private fun TaskFocusProgressBar(
    focusedMinutes: Int,
    targetMinutes: Int,
    fillColor: Color,
    trackColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val fraction = (focusedMinutes.toFloat() / targetMinutes.coerceAtLeast(1).toFloat())
        .coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )
        val fillWidth = (size.width * fraction).coerceAtLeast(if (fraction > 0f) size.height else 0f)
        if (fillWidth > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth.coerceAtMost(size.width), size.height),
                cornerRadius = corner
            )
        }
        val strokePx = 1.dp.toPx()
        drawRoundRect(
            color = borderColor,
            topLeft = Offset(strokePx / 2f, strokePx / 2f),
            size = Size(
                (size.width - strokePx).coerceAtLeast(0f),
                (size.height - strokePx).coerceAtLeast(0f)
            ),
            cornerRadius = corner,
            style = Stroke(width = strokePx)
        )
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
    val ledgeHeight = 3.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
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
                .retroLedgeSurface(
                    shape = PurrmodoroTheme.shapes.small,
                    containerColor = containerColor,
                    borderColor = colors.inkBorder,
                    ledgeColor = colors.surfaceLedge,
                    borderWidth = 1.5.dp,
                    ledgeHeight = ledgeHeight,
                    pressOffsetPx = { pressOffsetPxState.value }
                )
                .padding(bottom = ledgeHeight),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = PurrmodoroTheme.typography.labelBadge,
                color = contentColor,
                maxLines = 1,
                modifier = Modifier
                    .graphicsLayer { translationY = pressOffsetPxState.value }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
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
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = PurrmodoroTheme.typography.bodySmallBold,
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
