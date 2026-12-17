package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    val frameShape = RoundedCornerShape(6.dp)
    val segmentShape = RoundedCornerShape(2.dp)

    Row(
        modifier = modifier
            .height(barHeight)
            .clip(frameShape)
            .background(colors.surface)
            .border(1.5.dp, colors.inkBorder, frameShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(HP_SEGMENT_COUNT) { index ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(segmentShape)
                    .background(if (index < filledSegments) fillColor else colors.surfaceSubtle)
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
