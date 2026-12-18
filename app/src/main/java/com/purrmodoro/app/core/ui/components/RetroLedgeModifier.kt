package com.purrmodoro.app.core.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single-pass 2D retro bottom-ledge surface drawn with [drawBehind].
 *
 * Eliminates `IntrinsicSize.Min` double-measurement passes and supports GPU-phase press depression
 * via [pressOffsetPx] without triggering recomposition or relayout.
 */
fun Modifier.retroLedgeSurface(
    shape: Shape,
    containerColor: Color,
    borderColor: Color,
    ledgeColor: Color,
    borderWidth: Dp = 2.dp,
    ledgeHeight: Dp = 3.dp,
    pressOffsetPx: () -> Float = { 0f }
): Modifier = this.drawBehind {
    val ledgePx = ledgeHeight.toPx().coerceAtLeast(0f)
    val cardHeight = (size.height - ledgePx).coerceAtLeast(0f)
    if (size.width <= 0f || cardHeight <= 0f) return@drawBehind

    val faceSize = Size(size.width, cardHeight)
    val faceOutline = shape.createOutline(faceSize, layoutDirection, this)

    if (ledgePx > 0f) {
        translate(top = ledgePx) {
            drawOutline(outline = faceOutline, color = ledgeColor)
        }
    }

    val pressPx = pressOffsetPx().coerceIn(0f, ledgePx)
    translate(top = pressPx) {
        drawOutline(outline = faceOutline, color = containerColor)

        val strokePx = borderWidth.toPx()
        if (strokePx > 0f) {
            val insetWidth = (size.width - strokePx).coerceAtLeast(0f)
            val insetHeight = (cardHeight - strokePx).coerceAtLeast(0f)
            if (insetWidth > 0f && insetHeight > 0f) {
                val borderOutline = shape.createOutline(
                    size = Size(insetWidth, insetHeight),
                    layoutDirection = layoutDirection,
                    density = this
                )
                translate(left = strokePx / 2f, top = strokePx / 2f) {
                    drawOutline(
                        outline = borderOutline,
                        color = borderColor,
                        style = Stroke(width = strokePx)
                    )
                }
            }
        }
    }
}
