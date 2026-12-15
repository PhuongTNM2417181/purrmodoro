package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

@Composable
fun PurrCard(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    active: Boolean = false,
    containerColor: Color = PurrmodoroTheme.colors.surface,
    shape: Shape = PurrmodoroTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(PurrmodoroTheme.spacing.lg),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val borderColor = when {
        active -> colors.primary
        emphasized -> colors.textPrimary
        else -> colors.border
    }
    val borderWidth: Dp = if (emphasized || active) 1.5.dp else 1.dp

    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = colors.textPrimary
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrCardLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        PurrCard(modifier = Modifier.padding(16.dp)) {
            Text(text = "Study Algorithms", style = PurrmodoroTheme.typography.titleCard)
            Text(
                text = "25m focus session",
                style = PurrmodoroTheme.typography.bodyRegular,
                color = PurrmodoroTheme.colors.textSecondary
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrCardDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        PurrCard(emphasized = true, modifier = Modifier.padding(16.dp)) {
            Text(text = "Espresso Night Mode", style = PurrmodoroTheme.typography.titleCard)
            Text(
                text = "Emphasized border card",
                style = PurrmodoroTheme.typography.bodyRegular,
                color = PurrmodoroTheme.colors.textSecondary
            )
        }
    }
}
