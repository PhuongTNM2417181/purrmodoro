package com.purrmodoro.app.core.ui.components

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

@Composable
fun RetroHudPill(
    valueText: String,
    accentColor: Color,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    ledgeHeight: Dp = 3.dp
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.medium
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && onClick != null) (ledgeHeight - 1.dp).coerceAtLeast(0.dp) else 0.dp,
        animationSpec = tween(durationMillis = 60),
        label = "RetroHudPillPressOffset"
    )

    val clickModifier = if (onClick != null) {
        Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.height(IntrinsicSize.Min)) {
            // Solid rounded 2D bottom ledge
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = ledgeHeight)
                    .clip(shape)
                    .background(colors.surfaceLedge)
            )

            // Split two-tone pill face
            Row(
                modifier = Modifier
                    .padding(bottom = ledgeHeight)
                    .offset(y = pressOffset)
                    .height(IntrinsicSize.Min)
                    .clip(shape)
                    .background(colors.surface)
                    .border(width = 2.dp, color = colors.inkBorder, shape = shape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(accentColor)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.5.dp)
                        .background(colors.inkBorder)
                )
                Text(
                    text = valueText,
                    style = PurrmodoroTheme.typography.labelBadge,
                    color = colors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun RetroMenuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "MENU",
    showAlertDot: Boolean = false,
    ledgeHeight: Dp = 3.dp
) {
    val colors = PurrmodoroTheme.colors
    val shape = PurrmodoroTheme.shapes.medium
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed) (ledgeHeight - 1.dp).coerceAtLeast(0.dp) else 0.dp,
        animationSpec = tween(durationMillis = 60),
        label = "RetroMenuButtonPressOffset"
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
        Box {
            Box(modifier = Modifier.height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = ledgeHeight)
                        .clip(shape)
                        .background(colors.surfaceLedge)
                )
                Row(
                    modifier = Modifier
                        .padding(bottom = ledgeHeight)
                        .offset(y = pressOffset)
                        .clip(shape)
                        .background(colors.accentCoin)
                        .border(width = 2.dp, color = colors.inkBorder, shape = shape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BookMenuIcon(tint = colors.onAccent)
                    Text(
                        text = label,
                        style = PurrmodoroTheme.typography.labelBadge,
                        color = colors.onAccent,
                        maxLines = 1
                    )
                }
            }

            if (showAlertDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(colors.errorSick)
                        .border(1.5.dp, colors.inkBorder, CircleShape)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RetroHudLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroHudPill(
                    valueText = "7d",
                    accentColor = PurrmodoroTheme.colors.hudStreak,
                    icon = { FlameIcon() },
                    onClick = {}
                )
                RetroHudPill(
                    valueText = "240",
                    accentColor = PurrmodoroTheme.colors.accentCoin,
                    icon = { HeartIcon(tint = PurrmodoroTheme.colors.onAccent) },
                    onClick = {}
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroHudPill(
                    valueText = "2/2 Healthy",
                    accentColor = PurrmodoroTheme.colors.errorSick,
                    icon = { HeartIcon() },
                    onClick = {}
                )
                RetroMenuButton(onClick = {}, showAlertDot = true)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RetroHudDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Row(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RetroHudPill(
                valueText = "7d",
                accentColor = PurrmodoroTheme.colors.hudStreak,
                icon = { FlameIcon() },
                onClick = {}
            )
            RetroMenuButton(onClick = {}, showAlertDot = true)
        }
    }
}
