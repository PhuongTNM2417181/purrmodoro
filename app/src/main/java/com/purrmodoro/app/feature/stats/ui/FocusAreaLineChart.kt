package com.purrmodoro.app.feature.stats.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.feature.stats.domain.ChartData
import com.purrmodoro.app.feature.stats.domain.DailyFocusBucket
import com.purrmodoro.app.feature.stats.domain.StatsRange
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlin.math.roundToInt

/**
 * Pure Compose Canvas Area Line Chart with dashed gridlines, translucent Primary gradient fill,
 * interactive tap/drag snapping, and non-overlapping X-axis ticks.
 */
@Composable
fun FocusAreaLineChart(
    chartData: ChartData,
    selectedPointIndex: Int,
    onSelectPoint: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val typography = PurrmodoroTheme.typography
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val leftGutterPx = with(density) { 40.dp.toPx() }
    val rightPaddingPx = with(density) { 12.dp.toPx() }
    val topPaddingPx = with(density) { 12.dp.toPx() }
    val bottomPaddingPx = with(density) { 24.dp.toPx() }

    val bucketCount = chartData.buckets.size
    val currentOnSelectPoint by rememberUpdatedState(onSelectPoint)

    fun snapIndex(touchX: Float, widthPx: Float): Int? {
        if (bucketCount <= 0) return null
        if (bucketCount == 1) return 0
        val plotLeft = leftGutterPx
        val plotRight = (widthPx - rightPaddingPx).coerceAtLeast(plotLeft + 1f)
        val fraction = ((touchX - plotLeft) / (plotRight - plotLeft)).coerceIn(0f, 1f)
        return (fraction * (bucketCount - 1)).roundToInt().coerceIn(0, bucketCount - 1)
    }

    Canvas(
        modifier = modifier
            .pointerInput(chartData.range, bucketCount) {
                if (bucketCount <= 0) return@pointerInput
                detectTapGestures { offset ->
                    snapIndex(offset.x, size.width.toFloat())?.let(currentOnSelectPoint)
                }
            }
            .pointerInput(chartData.range, bucketCount) {
                if (bucketCount <= 0) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        snapIndex(offset.x, size.width.toFloat())?.let(currentOnSelectPoint)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        snapIndex(change.position.x, size.width.toFloat())?.let(currentOnSelectPoint)
                    }
                )
            }
    ) {
        val plotLeft = leftGutterPx
        val plotRight = (size.width - rightPaddingPx).coerceAtLeast(plotLeft + 1f)
        val plotTop = topPaddingPx
        val plotBottom = (size.height - bottomPaddingPx).coerceAtLeast(plotTop + 1f)
        val plotWidth = plotRight - plotLeft
        val plotHeight = plotBottom - plotTop
        val plotMidY = (plotTop + plotBottom) / 2f

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        val gridStroke = 1.dp.toPx()
        val labelStyle = typography.labelMicro

        // Y-axis gridlines and right-aligned minute labels
        val yLevels = listOf(
            plotTop to "${chartData.yAxisMaxMinutes}m",
            plotMidY to "${chartData.yAxisMidMinutes}m",
            plotBottom to "0m"
        )
        yLevels.forEach { (y, label) ->
            drawLine(
                color = colors.border,
                start = Offset(plotLeft, y),
                end = Offset(plotRight, y),
                strokeWidth = gridStroke,
                pathEffect = dashEffect
            )
            val measured = textMeasurer.measure(
                text = label,
                style = labelStyle.copy(color = colors.textSecondary)
            )
            val labelX = (plotLeft - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f)
            val labelY = (y - measured.size.height / 2f).coerceIn(
                0f,
                (size.height - measured.size.height).coerceAtLeast(0f)
            )
            drawText(textLayoutResult = measured, topLeft = Offset(labelX, labelY))
        }

        val buckets = chartData.buckets
        if (buckets.isEmpty()) {
            drawLine(
                color = colors.primary,
                start = Offset(plotLeft, plotBottom),
                end = Offset(plotRight, plotBottom),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val safeMax = chartData.yAxisMaxMinutes.coerceAtLeast(60).toFloat()
        val stepX = if (buckets.size > 1) plotWidth / (buckets.size - 1) else 0f

        val points = buckets.mapIndexed { index, bucket ->
            val x = if (buckets.size > 1) plotLeft + index * stepX else (plotLeft + plotRight) / 2f
            val normalizedY = (bucket.totalMinutes.coerceAtLeast(0).toFloat() / safeMax).coerceIn(0f, 1f)
            val y = plotBottom - normalizedY * plotHeight
            Offset(x, y)
        }

        // Translucent vertical gradient area fill beneath the curve
        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                lineTo(points[i].x, points[i].y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, plotBottom)
            lineTo(points.first().x, plotBottom)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    colors.primary.copy(alpha = 0.28f),
                    colors.primary.copy(alpha = 0.04f)
                ),
                startY = plotTop,
                endY = plotBottom
            )
        )

        // Subtle vertical dashed indicator at selected day
        val activeBucket = buckets.getOrNull(selectedPointIndex)
        val activePoint = if (activeBucket != null) points.getOrNull(selectedPointIndex) else null
        if (activePoint != null) {
            drawLine(
                color = colors.primary.copy(alpha = 0.45f),
                start = Offset(activePoint.x, plotTop),
                end = Offset(activePoint.x, plotBottom),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
        }

        // Primary continuous line stroke
        drawPath(
            path = linePath,
            color = colors.primary,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Data point dots
        val dotRadiusPx = when (chartData.range) {
            StatsRange.WEEK_7D -> 4.dp.toPx()
            StatsRange.MONTH_30D -> 2.5.dp.toPx()
        }
        val dotStrokePx = 1.75.dp.toPx()

        points.forEachIndexed { index, point ->
            if (index == selectedPointIndex && activeBucket != null) return@forEachIndexed
            drawCircle(
                color = colors.surface,
                radius = dotRadiusPx,
                center = point
            )
            drawCircle(
                color = colors.primary,
                radius = dotRadiusPx,
                center = point,
                style = Stroke(width = dotStrokePx)
            )
        }

        if (activePoint != null) {
            val activeOuterRadius = 6.dp.toPx()
            drawCircle(
                color = colors.primary,
                radius = activeOuterRadius,
                center = activePoint
            )
            drawCircle(
                color = colors.inkBorder,
                radius = activeOuterRadius,
                center = activePoint,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = colors.surface,
                radius = 2.dp.toPx(),
                center = activePoint
            )
        }

        // X-axis ticks clamped to prevent clipping/overlap on narrow 360dp screens
        val tickY = plotBottom + 8.dp.toPx()
        chartData.xAxisTicks.forEach { (tickIndex, label) ->
            val point = points.getOrNull(tickIndex) ?: return@forEach
            val isSelected = tickIndex == selectedPointIndex && activeBucket != null
            val tickColor = if (isSelected) colors.textPrimary else colors.textSecondary
            val measured = textMeasurer.measure(
                text = label,
                style = labelStyle.copy(color = tickColor)
            )
            val rawX = point.x - measured.size.width / 2f
            val minX = (plotLeft - 4.dp.toPx()).coerceAtLeast(0f)
            val maxX = (size.width - measured.size.width - 2.dp.toPx()).coerceAtLeast(minX)
            val clampedX = rawX.coerceIn(minX, maxX)
            drawText(textLayoutResult = measured, topLeft = Offset(clampedX, tickY))
        }
    }
}

private fun sampleWeekChartData(): ChartData {
    val today = LocalDate.parse("2026-12-17")
    val minutes = listOf(25, 0, 50, 75, 25, 100, 60)
    val counts = listOf(1, 0, 2, 2, 1, 3, 2)
    val days = listOf("Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu")
    val buckets = minutes.mapIndexed { idx, min ->
        DailyFocusBucket(
            date = today.minus(6 - idx, DateTimeUnit.DAY),
            totalMinutes = min,
            sessionCount = counts[idx],
            isToday = idx == 6
        )
    }
    return ChartData(
        range = StatsRange.WEEK_7D,
        buckets = buckets,
        yAxisMaxMinutes = 120,
        yAxisMidMinutes = 60,
        xAxisTicks = days.mapIndexed { idx, label -> idx to label }
    )
}

private fun sampleEmptyWeekChartData(): ChartData {
    val today = LocalDate.parse("2026-12-17")
    val days = listOf("Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu")
    val buckets = List(7) { idx ->
        DailyFocusBucket(
            date = today.minus(6 - idx, DateTimeUnit.DAY),
            totalMinutes = 0,
            sessionCount = 0,
            isToday = idx == 6
        )
    }
    return ChartData(
        range = StatsRange.WEEK_7D,
        buckets = buckets,
        yAxisMaxMinutes = 60,
        yAxisMidMinutes = 30,
        xAxisTicks = days.mapIndexed { idx, label -> idx to label }
    )
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun FocusAreaLineChartLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Box(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.surface)
                .padding(16.dp)
        ) {
            FocusAreaLineChart(
                chartData = sampleWeekChartData(),
                selectedPointIndex = 5,
                onSelectPoint = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun FocusAreaLineChartDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Box(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.surface)
                .padding(16.dp)
        ) {
            FocusAreaLineChart(
                chartData = sampleEmptyWeekChartData(),
                selectedPointIndex = 6,
                onSelectPoint = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            )
        }
    }
}
