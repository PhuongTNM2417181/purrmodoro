package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    Box(modifier = modifier.height(IntrinsicSize.Min)) {
        if (ledgeHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(top = ledgeHeight)
                    .clip(shape)
                    .background(ledgeColor)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = ledgeHeight)
                .clip(shape)
                .background(containerColor)
                .border(width = borderWidth, color = borderColor, shape = shape)
                .padding(contentPadding)
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.textPrimary) {
                content()
            }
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
