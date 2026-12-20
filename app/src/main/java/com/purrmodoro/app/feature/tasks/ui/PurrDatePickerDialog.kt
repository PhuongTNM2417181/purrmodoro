package com.purrmodoro.app.feature.tasks.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.components.retroLedgeSurface
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

@Composable
internal fun PurrDatePickerDialog(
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
