package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

@Composable
fun CatHpBar(
    healthPoint: Int,
    modifier: Modifier = Modifier,
    maxHealthPoint: Int = 100,
    barHeight: Dp = 8.dp
) {
    val colors = PurrmodoroTheme.colors
    val safeMax = maxHealthPoint.coerceAtLeast(1)
    val clampedHp = healthPoint.coerceIn(0, safeMax)
    val fraction = clampedHp.toFloat() / safeMax.toFloat()
    val percentage = (fraction * 100f).toInt()

    val fillColor = when {
        percentage > 50 -> colors.secondary
        percentage in 26..50 -> colors.accentCoin
        else -> colors.errorSick
    }

    val shape = PurrmodoroTheme.shapes.small
    Box(
        modifier = modifier
            .height(barHeight)
            .clip(shape)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.border, shape)
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(fillColor)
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CatHpBar(healthPoint = 80, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 40, modifier = Modifier.fillMaxWidth())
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CatHpBar(healthPoint = 100, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 30, modifier = Modifier.fillMaxWidth())
            CatHpBar(healthPoint = 15, modifier = Modifier.fillMaxWidth())
        }
    }
}
