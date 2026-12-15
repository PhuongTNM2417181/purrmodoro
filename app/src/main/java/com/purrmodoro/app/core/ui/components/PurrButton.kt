package com.purrmodoro.app.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.purrmodoro.app.core.theme.PurrmodoroTheme

enum class PurrButtonVariant {
    Primary,
    Secondary,
    Outline,
    Danger
}

@Composable
fun PurrButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PurrButtonVariant = PurrButtonVariant.Primary,
    enabled: Boolean = true,
    shape: Shape = PurrmodoroTheme.shapes.medium,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val colors = PurrmodoroTheme.colors
    val containerColor = when (variant) {
        PurrButtonVariant.Primary -> colors.primary
        PurrButtonVariant.Secondary -> colors.secondary
        PurrButtonVariant.Outline -> colors.surface
        PurrButtonVariant.Danger -> colors.errorSick
    }
    val contentColor = when (variant) {
        PurrButtonVariant.Primary -> colors.onPrimary
        PurrButtonVariant.Secondary -> colors.onPrimary
        PurrButtonVariant.Outline -> colors.textPrimary
        PurrButtonVariant.Danger -> colors.onPrimary
    }
    val borderColor = when (variant) {
        PurrButtonVariant.Primary -> colors.primary
        PurrButtonVariant.Secondary -> colors.secondary
        PurrButtonVariant.Outline -> colors.textPrimary
        PurrButtonVariant.Danger -> colors.errorSick
    }

    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = colors.surfaceSubtle,
            disabledContentColor = colors.textSecondary
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (enabled) borderColor else colors.border
        ),
        contentPadding = contentPadding,
        content = content
    )
}

@Preview(showBackground = true)
@Composable
private fun PurrButtonLightPreview() {
    PurrmodoroTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PurrButton(onClick = {}) { Text("FOCUS NOW") }
            PurrButton(onClick = {}, variant = PurrButtonVariant.Secondary) { Text("CURE CAT") }
            PurrButton(onClick = {}, variant = PurrButtonVariant.Danger) { Text("GIVE UP") }
            PurrButton(onClick = {}, variant = PurrButtonVariant.Outline) { Text("PAUSE") }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PurrButtonDarkPreview() {
    PurrmodoroTheme(darkTheme = true) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PurrButton(onClick = {}) { Text("START FOCUS") }
            PurrButton(onClick = {}, variant = PurrButtonVariant.Outline) { Text("CANCEL") }
        }
    }
}
