package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

/**
 * Minimal Compose Canvas placeholder icons for HUD and Bottom Navigation.
 * Isolated here so they can be swapped for dedicated pixel PNGs later without
 * touching feature screens.
 */

@Composable
fun FlameIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = PurrmodoroTheme.colors.onPrimary,
    innerTint: Color = PurrmodoroTheme.colors.accentCoin
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val outer = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            cubicTo(w * 0.78f, h * 0.34f, w * 0.88f, h * 0.56f, w * 0.76f, h * 0.78f)
            cubicTo(w * 0.68f, h * 0.90f, w * 0.58f, h * 0.94f, w * 0.50f, h * 0.94f)
            cubicTo(w * 0.32f, h * 0.94f, w * 0.16f, h * 0.78f, w * 0.22f, h * 0.54f)
            cubicTo(w * 0.26f, h * 0.38f, w * 0.42f, h * 0.28f, w * 0.50f, h * 0.08f)
            close()
        }
        drawPath(path = outer, color = tint)

        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.44f)
            cubicTo(w * 0.64f, h * 0.58f, w * 0.66f, h * 0.74f, w * 0.50f, h * 0.84f)
            cubicTo(w * 0.34f, h * 0.74f, w * 0.36f, h * 0.58f, w * 0.50f, h * 0.44f)
            close()
        }
        drawPath(path = inner, color = innerTint)
    }
}

@Composable
fun HeartIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = PurrmodoroTheme.colors.onPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val heart = Path().apply {
            moveTo(w * 0.50f, h * 0.86f)
            cubicTo(w * 0.14f, h * 0.62f, w * 0.10f, h * 0.26f, w * 0.30f, h * 0.18f)
            cubicTo(w * 0.42f, h * 0.14f, w * 0.48f, h * 0.24f, w * 0.50f, h * 0.30f)
            cubicTo(w * 0.52f, h * 0.24f, w * 0.58f, h * 0.14f, w * 0.70f, h * 0.18f)
            cubicTo(w * 0.90f, h * 0.26f, w * 0.86f, h * 0.62f, w * 0.50f, h * 0.86f)
            close()
        }
        drawPath(path = heart, color = tint)
    }
}

@Composable
fun BookMenuIcon(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    tint: Color = PurrmodoroTheme.colors.onAccent
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.12f),
            size = Size(w * 0.68f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.34f, h * 0.14f),
            end = Offset(w * 0.34f, h * 0.86f),
            strokeWidth = w * 0.10f
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.38f),
            end = Offset(w * 0.70f, h * 0.38f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.46f, h * 0.58f),
            end = Offset(w * 0.66f, h * 0.58f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun TasksIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = PurrmodoroTheme.colors.textPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.10f
        val rows = listOf(0.24f, 0.52f, 0.80f)
        rows.forEach { y ->
            drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.22f, h * y))
            drawLine(
                color = tint,
                start = Offset(w * 0.40f, h * y),
                end = Offset(w * 0.86f, h * y),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun CafeCupIcon(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = PurrmodoroTheme.colors.onPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Steam lines
        drawLine(
            color = tint,
            start = Offset(w * 0.36f, h * 0.26f),
            end = Offset(w * 0.36f, h * 0.14f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.54f, h * 0.24f),
            end = Offset(w * 0.54f, h * 0.10f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round
        )
        // Cup body
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.18f, h * 0.36f),
            size = Size(w * 0.52f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke
        )
        // Cup handle
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.62f, h * 0.42f),
            size = Size(w * 0.22f, h * 0.26f),
            style = stroke
        )
        // Saucer
        drawLine(
            color = tint,
            start = Offset(w * 0.14f, h * 0.86f),
            end = Offset(w * 0.78f, h * 0.86f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun StatsChartIcon(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = PurrmodoroTheme.colors.textPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barWidth = w * 0.18f
        val radius = CornerRadius(w * 0.06f, w * 0.06f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.52f),
            size = Size(barWidth, h * 0.34f),
            cornerRadius = radius
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.42f, h * 0.22f),
            size = Size(barWidth, h * 0.64f),
            cornerRadius = radius
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.68f, h * 0.38f),
            size = Size(barWidth, h * 0.48f),
            cornerRadius = radius
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.10f, h * 0.88f),
            end = Offset(w * 0.90f, h * 0.88f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun BackArrowIcon(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    tint: Color = PurrmodoroTheme.colors.textPrimary
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val chevron = Path().apply {
            moveTo(w * 0.56f, h * 0.18f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.56f, h * 0.82f)
        }
        drawPath(path = chevron, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.24f, h * 0.50f),
            end = Offset(w * 0.86f, h * 0.50f),
            strokeWidth = w * 0.16f,
            cap = StrokeCap.Round
        )
    }
}
