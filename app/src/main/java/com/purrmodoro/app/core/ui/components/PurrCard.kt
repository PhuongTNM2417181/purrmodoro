package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    ledgeHeight: Dp = 3.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val borderColor = when {
        active -> colors.primary
        emphasized -> colors.inkBorder
        else -> colors.border
    }
    val ledgeColor = when {
        active -> colors.primary
        emphasized -> colors.surfaceLedge
        else -> colors.border
    }
    val borderWidth: Dp = if (emphasized || active) 2.dp else 1.5.dp

    Column(
        modifier = modifier
            .retroLedgeSurface(
                shape = shape,
                containerColor = containerColor,
                borderColor = borderColor,
                ledgeColor = ledgeColor,
                borderWidth = borderWidth,
                ledgeHeight = ledgeHeight
            )
            .padding(bottom = ledgeHeight)
            .padding(contentPadding)
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrCardLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Column(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp)
        ) {
            PurrCard(emphasized = true) {
                Text(text = "Design UI Components", style = PurrmodoroTheme.typography.titleCard)
                Text(
                    text = "0/25m to unlock +20c",
                    style = PurrmodoroTheme.typography.bodyRegular,
                    color = PurrmodoroTheme.colors.textSecondary
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrCardDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .background(PurrmodoroTheme.colors.background)
                .padding(16.dp)
        ) {
            PurrCard(emphasized = true) {
                Text(text = "Espresso Night Mode", style = PurrmodoroTheme.typography.titleCard)
                Text(
                    text = "Rounded 2D bottom-ledge card",
                    style = PurrmodoroTheme.typography.bodyRegular,
                    color = PurrmodoroTheme.colors.textSecondary
                )
            }
        }
    }
}
