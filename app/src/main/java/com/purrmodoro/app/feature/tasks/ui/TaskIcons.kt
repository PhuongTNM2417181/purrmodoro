package com.purrmodoro.app.feature.tasks.ui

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

@Composable
internal fun CloseModalIcon(
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.14f
        drawLine(
            color = tint,
            start = Offset(w * 0.20f, h * 0.20f),
            end = Offset(w * 0.80f, h * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.80f, h * 0.20f),
            end = Offset(w * 0.20f, h * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
internal fun PencilIcon(
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val body = Path().apply {
            moveTo(w * 0.16f, h * 0.84f)
            lineTo(w * 0.22f, h * 0.60f)
            lineTo(w * 0.68f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.32f)
            lineTo(w * 0.40f, h * 0.78f)
            close()
        }
        drawPath(path = body, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.58f, h * 0.24f),
            end = Offset(w * 0.76f, h * 0.42f),
            strokeWidth = w * 0.10f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
internal fun TrashIcon(
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = w * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Lid handle
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, h * 0.10f),
            size = Size(w * 0.28f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            style = stroke
        )
        // Lid bar
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.26f),
            end = Offset(w * 0.84f, h * 0.26f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        // Bin body
        val bin = Path().apply {
            moveTo(w * 0.24f, h * 0.26f)
            lineTo(w * 0.30f, h * 0.86f)
            lineTo(w * 0.70f, h * 0.86f)
            lineTo(w * 0.76f, h * 0.26f)
        }
        drawPath(path = bin, color = tint, style = stroke)
        // Inner vertical lines
        drawLine(
            color = tint,
            start = Offset(w * 0.42f, h * 0.42f),
            end = Offset(w * 0.44f, h * 0.72f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.58f, h * 0.42f),
            end = Offset(w * 0.56f, h * 0.72f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )
    }
}
