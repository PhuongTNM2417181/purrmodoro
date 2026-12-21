package com.purrmodoro.app.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

enum class PurrButtonVariant {
    Primary,
    Secondary,
    Break,
    Accent,
    Outline,
    Danger
}

@Composable
fun PurrButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PurrButtonVariant = PurrButtonVariant.Primary,
    enabled: Boolean = true,
    shape: Shape = PurrmodoroTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ledgeHeight: Dp = 4.dp,
    content: @Composable RowScope.() -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColor = if (enabled) {
        when (variant) {
            PurrButtonVariant.Primary -> colors.primary
            PurrButtonVariant.Secondary -> colors.secondary
            PurrButtonVariant.Break -> colors.breakAccent
            PurrButtonVariant.Accent -> colors.accentCoin
            PurrButtonVariant.Outline -> colors.surface
            PurrButtonVariant.Danger -> colors.errorSick
        }
    } else {
        colors.surfaceSubtle
    }

    val contentColor = if (enabled) {
        when (variant) {
            PurrButtonVariant.Primary -> colors.onPrimary
            PurrButtonVariant.Secondary -> colors.onPrimary
            PurrButtonVariant.Break -> colors.onPrimary
            PurrButtonVariant.Accent -> colors.onAccent
            PurrButtonVariant.Outline -> colors.textPrimary
            PurrButtonVariant.Danger -> colors.onPrimary
        }
    } else {
        colors.textSecondary
    }

    val borderColor = if (enabled) colors.inkBorder else colors.border
    val ledgeColor = if (enabled) colors.surfaceLedge else colors.border
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed && enabled) (ledgeHeight - 1.dp).coerceAtLeast(0.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "PurrButtonPressOffset"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .retroLedgeSurface(
                shape = shape,
                containerColor = containerColor,
                borderColor = borderColor,
                ledgeColor = ledgeColor,
                borderWidth = 2.dp,
                ledgeHeight = ledgeHeight,
                pressOffsetPx = { pressOffsetPxState.value }
            )
            .padding(bottom = ledgeHeight),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer { translationY = pressOffsetPxState.value }
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTextStyle(value = typography.buttonLabel) {
                    content()
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrButtonLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PurrButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("FOCUS NOW") }
            PurrButton(
                onClick = {},
                variant = PurrButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth()
            ) { Text("CURE (1)") }
            PurrButton(
                onClick = {},
                variant = PurrButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth()
            ) { Text("CANCEL") }
            PurrButton(
                onClick = {},
                variant = PurrButtonVariant.Danger,
                modifier = Modifier.fillMaxWidth()
            ) { Text("GIVE UP") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrButtonDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PurrButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("START FOCUS") }
            PurrButton(
                onClick = {},
                variant = PurrButtonVariant.Outline,
                modifier = Modifier.fillMaxWidth()
            ) { Text("CANCEL") }
        }
    }
}
