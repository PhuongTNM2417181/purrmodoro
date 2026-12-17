package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purrmodoro.app.core.theme.PurrmodoroTheme
import com.purrmodoro.app.domain.model.CatRarity

@Composable
fun RarityBadge(
    rarity: CatRarity,
    modifier: Modifier = Modifier
) {
    val colors = PurrmodoroTheme.colors
    val (foreground, background) = when (rarity) {
        CatRarity.BASIC -> colors.rarityBasic to colors.rarityBasicBg
        CatRarity.EPIC -> colors.rarityEpic to colors.rarityEpicBg
        CatRarity.LEGENDARY -> colors.rarityLegendary to colors.rarityLegendaryBg
    }

    Surface(
        modifier = modifier,
        shape = PurrmodoroTheme.shapes.small,
        color = background,
        border = BorderStroke(1.5.dp, foreground),
        shadowElevation = 0.dp
    ) {
        Text(
            text = rarity.name,
            style = PurrmodoroTheme.typography.labelBadge.copy(fontSize = 10.sp),
            color = foreground,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RarityBadgeLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Row(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RarityBadge(CatRarity.BASIC)
            RarityBadge(CatRarity.EPIC)
            RarityBadge(CatRarity.LEGENDARY)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RarityBadgeDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Row(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RarityBadge(CatRarity.BASIC)
            RarityBadge(CatRarity.EPIC)
            RarityBadge(CatRarity.LEGENDARY)
        }
    }
}
