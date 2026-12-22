package com.purrmodoro.app.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

/**
 * Full-width tactile pill displayed at the top of the Tasks list when an active/paused session
 * is a Free Focus session, Break, or linked to a task not currently visible in the filtered list.
 */
@Composable
fun FreeFocusTimerBanner(
    label: String,
    formattedRemaining: String,
    isExpiredPendingClaim: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shape = RoundedCornerShape(14.dp)
    val ledgeHeight = 3.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColor = if (isExpiredPendingClaim) colors.accentCoin else colors.secondary
    val contentColor = if (isExpiredPendingClaim) colors.onAccent else colors.onPrimary

    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).coerceAtLeast(0.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "FreeFocusBannerPressOffset"
    )

    val trailingText = if (isExpiredPendingClaim) {
        "CLAIM →"
    } else {
        "$formattedRemaining →"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .retroLedgeSurface(
                shape = shape,
                containerColor = containerColor,
                borderColor = colors.inkBorder,
                ledgeColor = colors.surfaceLedge,
                borderWidth = 2.dp,
                ledgeHeight = ledgeHeight,
                pressOffsetPx = { pressOffsetPxState.value }
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer { translationY = pressOffsetPxState.value }
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp + ledgeHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CafeCupIcon(size = 18.dp, tint = contentColor)

        Text(
            text = label,
            style = typography.bodySmallBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = trailingText,
            style = typography.buttonLabel,
            color = contentColor,
            maxLines = 1
        )
    }
}

/**
 * Compact tactile pill placed directly inside a linked Task card in place of its `FOCUS` button
 * while a session linked to that task is active, paused, or waiting to be claimed.
 */
@Composable
fun InlineTaskTimerPill(
    formattedRemaining: String,
    isPaused: Boolean,
    isExpiredPendingClaim: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val shape = PurrmodoroTheme.shapes.medium
    val ledgeHeight = 3.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColor = if (isExpiredPendingClaim) colors.accentCoin else colors.secondary
    val contentColor = if (isExpiredPendingClaim) colors.onAccent else colors.onPrimary

    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).coerceAtLeast(0.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "InlineTaskTimerPillPressOffset"
    )

    val text = when {
        isExpiredPendingClaim -> "CLAIM"
        isPaused -> "II $formattedRemaining"
        else -> formattedRemaining
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 84.dp, minHeight = 48.dp)
            .retroLedgeSurface(
                shape = shape,
                containerColor = containerColor,
                borderColor = colors.inkBorder,
                ledgeColor = colors.surfaceLedge,
                borderWidth = 2.dp,
                ledgeHeight = ledgeHeight,
                pressOffsetPx = { pressOffsetPxState.value }
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer { translationY = pressOffsetPxState.value }
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp + ledgeHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
    ) {
        if (!isPaused || isExpiredPendingClaim) {
            CafeCupIcon(size = 16.dp, tint = contentColor)
        }
        Text(
            text = text,
            style = typography.labelBadge,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ActiveFocusTimerPillsLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FreeFocusTimerBanner(
                label = "FREE FOCUS",
                formattedRemaining = "18:42",
                isExpiredPendingClaim = false,
                onClick = {}
            )
            FreeFocusTimerBanner(
                label = "SESSION FINISHED",
                formattedRemaining = "00:00",
                isExpiredPendingClaim = true,
                onClick = {}
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InlineTaskTimerPill(
                    formattedRemaining = "18:42",
                    isPaused = false,
                    isExpiredPendingClaim = false,
                    onClick = {}
                )
                InlineTaskTimerPill(
                    formattedRemaining = "12:05",
                    isPaused = true,
                    isExpiredPendingClaim = false,
                    onClick = {}
                )
                InlineTaskTimerPill(
                    formattedRemaining = "00:00",
                    isPaused = false,
                    isExpiredPendingClaim = true,
                    onClick = {}
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActiveFocusTimerPillsDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FreeFocusTimerBanner(
                label = "FREE FOCUS",
                formattedRemaining = "18:42",
                isExpiredPendingClaim = false,
                onClick = {}
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InlineTaskTimerPill(
                    formattedRemaining = "18:42",
                    isPaused = false,
                    isExpiredPendingClaim = false,
                    onClick = {}
                )
                InlineTaskTimerPill(
                    formattedRemaining = "00:00",
                    isPaused = false,
                    isExpiredPendingClaim = true,
                    onClick = {}
                )
            }
        }
    }
}
