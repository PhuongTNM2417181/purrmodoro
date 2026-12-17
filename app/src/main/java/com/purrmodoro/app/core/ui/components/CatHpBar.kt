package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import kotlin.math.roundToInt

private const val HP_SEGMENT_COUNT = 10

@Composable
fun CatHpBar(
    healthPoint: Int,
    modifier: Modifier = Modifier,
    maxHealthPoint: Int = 100,
    barHeight: Dp = 12.dp
) {
    val colors = PurrmodoroTheme.colors
    val safeMax = maxHealthPoint.coerceAtLeast(1)
    val clampedHp = healthPoint.coerceIn(0, safeMax)
    val fraction = clampedHp.toFloat() / safeMax.toFloat()
    val percentage = (fraction * 100f).toInt()
    val filledSegments = if (clampedHp == 0) {
        0
    } else {
        (fraction * HP_SEGMENT_COUNT).roundToInt().coerceIn(1, HP_SEGMENT_COUNT)
    }

    val fillColor = when {
        percentage > 50 -> colors.secondary
        percentage in 26..50 -> colors.accentCoin
        else -> colors.errorSick
    }
    val emptySegmentColor = colors.surfaceSubtle
    val frameBgColor = colors.surface
    val borderColor = colors.inkBorder

    Canvas(
        modifier = modifier.height(barHeight)
    ) {
        val strokePx = 1.5.dp.toPx()
        val outerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        val innerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        val innerPadding = 2.dp.toPx() + strokePx / 2f
        val gapPx = 2.dp.toPx()

        // Outer background
        drawRoundRect(
            color = frameBgColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = outerRadius
        )

        // 10 discrete HP segments in a single draw pass (zero child LayoutNodes or clips)
        val contentWidth = (size.width - innerPadding * 2f).coerceAtLeast(0f)
        val contentHeight = (size.height - innerPadding * 2f).coerceAtLeast(0f)
        if (contentWidth > 0f && contentHeight > 0f) {
            val totalGapWidth = gapPx * (HP_SEGMENT_COUNT - 1)
            val segmentWidth = ((contentWidth - totalGapWidth) / HP_SEGMENT_COUNT).coerceAtLeast(1f)
            val segmentSize = Size(segmentWidth, contentHeight)
            for (index in 0 until HP_SEGMENT_COUNT) {
                val left = innerPadding + index * (segmentWidth + gapPx)
                drawRoundRect(
                    color = if (index < filledSegments) fillColor else emptySegmentColor,
                    topLeft = Offset(left, innerPadding),
                    size = segmentSize,
                    cornerRadius = innerRadius
                )
            }
        }

        // Crisp ink border
        val borderWidth = (size.width - strokePx).coerceAtLeast(0f)
        val borderHeight = (size.height - strokePx).coerceAtLeast(0f)
        if (borderWidth > 0f && borderHeight > 0f) {
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(borderWidth, borderHeight),
                cornerRadius = outerRadius,
                style = Stroke(width = strokePx)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CatHpBarLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CatHpBar(healthPoint = 85, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 45, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 20, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 0, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CatHpBarDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CatHpBar(healthPoint = 100, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 45, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 15, modifier = Modifier.fillMaxWidth())
        }
    }
}
