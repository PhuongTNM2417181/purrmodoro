package com.purrmodoro.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class PurrmodoroShapes(
    val small: RoundedCornerShape = RoundedCornerShape(8.dp),
    val medium: RoundedCornerShape = RoundedCornerShape(12.dp),
    val large: RoundedCornerShape = RoundedCornerShape(16.dp),
    val pill: RoundedCornerShape = RoundedCornerShape(999.dp)
)

@Immutable
data class PurrmodoroSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp
)

internal val LocalPurrmodoroShapes = staticCompositionLocalOf { PurrmodoroShapes() }
internal val LocalPurrmodoroSpacing = staticCompositionLocalOf { PurrmodoroSpacing() }

object PurrmodoroTheme {
    val colors: PurrmodoroColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPurrmodoroColors.current

    val typography: PurrmodoroTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalPurrmodoroTypography.current

    val shapes: PurrmodoroShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalPurrmodoroShapes.current

    val spacing: PurrmodoroSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalPurrmodoroSpacing.current
}

@Composable
fun PurrmodoroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkPurrmodoroColors else LightPurrmodoroColors
    val typography = DefaultPurrmodoroTypography
    val shapes = PurrmodoroShapes()
    val spacing = PurrmodoroSpacing()

    val materialColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.secondary,
            tertiary = colors.accentCoin,
            onTertiary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceSubtle,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.errorSick,
            scrim = colors.scrim
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.secondary,
            tertiary = colors.accentCoin,
            onTertiary = colors.onAccent,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceSubtle,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.errorSick,
            scrim = colors.scrim
        )
    }

    val materialShapes = Shapes(
        small = shapes.small,
        medium = shapes.medium,
        large = shapes.large
    )

    CompositionLocalProvider(
        LocalPurrmodoroColors provides colors,
        LocalPurrmodoroTypography provides typography,
        LocalPurrmodoroShapes provides shapes,
        LocalPurrmodoroSpacing provides spacing
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = typography.toMaterialTypography(),
            shapes = materialShapes,
            content = content
        )
    }
}
