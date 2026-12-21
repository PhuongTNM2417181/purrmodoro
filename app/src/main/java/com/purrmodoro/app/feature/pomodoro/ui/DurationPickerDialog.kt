package com.purrmodoro.app.feature.pomodoro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.core.ui.components.PurrButton
import com.purrmodoro.app.core.ui.components.PurrButtonVariant
import com.purrmodoro.app.core.ui.components.PurrCard
import com.purrmodoro.app.domain.model.EconomyConfig
import com.purrmodoro.app.domain.model.SessionMode
import kotlin.math.roundToInt

@Composable
fun DurationPickerDialog(
    mode: SessionMode,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val minMinutes = if (mode == SessionMode.FOCUS) {
        EconomyConfig.MIN_FOCUS_MINUTES
    } else {
        EconomyConfig.MIN_BREAK_MINUTES
    }
    val maxMinutes = if (mode == SessionMode.FOCUS) {
        EconomyConfig.MAX_FOCUS_MINUTES
    } else {
        EconomyConfig.MAX_BREAK_MINUTES
    }
    val presets = if (mode == SessionMode.FOCUS) {
        listOf(25, 50, 90, 120)
    } else {
        listOf(5, 15, 30, 60)
    }

    var selectedMinutes by rememberSaveable(mode, initialMinutes) {
        mutableIntStateOf(initialMinutes.coerceIn(minMinutes, maxMinutes))
    }

    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shapes = PurrmodoroTheme.shapes
    val haptics = LocalHapticFeedback.current
    val accentColor = if (mode == SessionMode.BREAK) colors.breakAccent else colors.primary

    Dialog(onDismissRequest = onDismiss) {
        PurrCard(
            emphasized = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = if (mode == SessionMode.FOCUS) "FOCUS DURATION" else "BREAK DURATION",
                    style = typography.headlineScreen,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose between $minMinutes and $maxMinutes minutes.",
                    style = typography.bodyRegular,
                    color = colors.textSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${selectedMinutes.toString().padStart(2, '0')}:00",
                        style = typography.displayTimer,
                        color = accentColor
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Slider(
                    value = selectedMinutes.toFloat(),
                    onValueChange = { rawValue ->
                        val rounded = rawValue.roundToInt().coerceIn(minMinutes, maxMinutes)
                        if (rounded != selectedMinutes) {
                            selectedMinutes = rounded
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    valueRange = minMinutes.toFloat()..maxMinutes.toFloat(),
                    steps = 0,
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = colors.surfaceSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${minMinutes}m",
                        style = typography.labelBadge,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "${maxMinutes}m",
                        style = typography.labelBadge,
                        color = colors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val isSelected = selectedMinutes == preset
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(role = Role.Button) {
                                    selectedMinutes = preset
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                            shape = shapes.small,
                            color = if (isSelected) accentColor else colors.surfaceSubtle,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (isSelected) colors.inkBorder else colors.border
                            ),
                            shadowElevation = 0.dp
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = "${preset}m",
                                    style = typography.labelBadge,
                                    color = if (isSelected) colors.onPrimary else colors.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PurrButton(
                        onClick = onDismiss,
                        variant = PurrButtonVariant.Outline,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "CANCEL")
                    }
                    PurrButton(
                        onClick = { onConfirm(selectedMinutes) },
                        variant = if (mode == SessionMode.BREAK) {
                            PurrButtonVariant.Break
                        } else {
                            PurrButtonVariant.Primary
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "APPLY")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DurationPickerDialogLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Box(modifier = Modifier.background(PurrmodoroTheme.colors.background)) {
            DurationPickerDialog(
                mode = SessionMode.FOCUS,
                initialMinutes = 25,
                onDismiss = {},
                onConfirm = {}
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DurationPickerDialogDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Box(modifier = Modifier.background(PurrmodoroTheme.colors.background)) {
            DurationPickerDialog(
                mode = SessionMode.BREAK,
                initialMinutes = 15,
                onDismiss = {},
                onConfirm = {}
            )
        }
    }
}
