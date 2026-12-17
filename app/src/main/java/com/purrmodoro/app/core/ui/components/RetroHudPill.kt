package com.purrmodoro.app.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed && onClick != null) (ledgeHeight - 1.dp).coerceAtLeast(0.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
        animationSpec = tween(durationMillis = 60),
        label = "RetroHudPillPressOffset"
    )
    var accentWidthPx by remember { mutableFloatStateOf(0f) }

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
        Row(
            modifier = Modifier
                .drawBehind {
                    val ledgePx = ledgeHeight.toPx().coerceAtLeast(0f)
                    val faceHeight = (size.height - ledgePx).coerceAtLeast(0f)
                    if (size.width <= 0f || faceHeight <= 0f) return@drawBehind

                    val faceSize = Size(size.width, faceHeight)
                    val faceOutline = shape.createOutline(faceSize, layoutDirection, this)

                    if (ledgePx > 0f) {
                        translate(top = ledgePx) {
                            drawOutline(outline = faceOutline, color = colors.surfaceLedge)
                        }
                    }

                    val pressPx = pressOffsetPxState.value.coerceIn(0f, ledgePx)
                    translate(top = pressPx) {
                        val facePath = Path().apply { addOutline(faceOutline) }
                        clipPath(facePath) {
                            drawRect(color = colors.surface, topLeft = Offset.Zero, size = faceSize)
                            val splitX = accentWidthPx.coerceIn(0f, size.width)
                            if (splitX > 0f) {
                                drawRect(
                                    color = accentColor,
                                    topLeft = Offset.Zero,
                                    size = Size(splitX, faceHeight)
                                )
                                drawLine(
                                    color = colors.inkBorder,
                                    start = Offset(splitX, 0f),
                                    end = Offset(splitX, faceHeight),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                        }

                        val strokePx = 2.dp.toPx()
                        val insetWidth = (size.width - strokePx).coerceAtLeast(0f)
                        val insetHeight = (faceHeight - strokePx).coerceAtLeast(0f)
                        if (insetWidth > 0f && insetHeight > 0f) {
                            val borderOutline = shape.createOutline(
                                size = Size(insetWidth, insetHeight),
                                layoutDirection = layoutDirection,
                                density = this
                            )
                            translate(left = strokePx / 2f, top = strokePx / 2f) {
                                drawOutline(
                                    outline = borderOutline,
                                    color = colors.inkBorder,
                                    style = Stroke(width = strokePx)
                                )
                            }
                        }
                    }
                }
                .padding(bottom = ledgeHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .onSizeChanged { accentWidthPx = it.width.toFloat() }
                    .graphicsLayer { translationY = pressOffsetPxState.value }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Text(
                text = valueText,
                style = PurrmodoroTheme.typography.labelBadge,
                color = colors.textPrimary,
                maxLines = 1,
                modifier = Modifier
                    .graphicsLayer { translationY = pressOffsetPxState.value }
                    .padding(start = 13.5.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
            )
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
    val targetPressPx = with(LocalDensity.current) {
        if (isPressed) (ledgeHeight - 1.dp).coerceAtLeast(0.dp).toPx() else 0f
    }
    val pressOffsetPxState = animateFloatAsState(
        targetValue = targetPressPx,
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
            Box(
                modifier = Modifier
                    .retroLedgeSurface(
                        shape = shape,
                        containerColor = colors.accentCoin,
                        borderColor = colors.inkBorder,
                        ledgeColor = colors.surfaceLedge,
                        borderWidth = 2.dp,
                        ledgeHeight = ledgeHeight,
                        pressOffsetPx = { pressOffsetPxState.value }
                    )
                    .padding(bottom = ledgeHeight)
            ) {
                Row(
                    modifier = Modifier
                        .graphicsLayer { translationY = pressOffsetPxState.value }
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
