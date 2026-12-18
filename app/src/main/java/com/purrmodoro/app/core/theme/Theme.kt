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

private val DefaultPurrmodoroShapes = PurrmodoroShapes()
private val DefaultPurrmodoroSpacing = PurrmodoroSpacing()
private val DefaultMaterialShapes = Shapes(
    small = DefaultPurrmodoroShapes.small,
    medium = DefaultPurrmodoroShapes.medium,
    large = DefaultPurrmodoroShapes.large
)
private val DefaultMaterialTypography = DefaultPurrmodoroTypography.toMaterialTypography()

private val LightMaterialColorScheme = lightColorScheme(
    primary = LightPurrmodoroColors.primary,
    onPrimary = LightPurrmodoroColors.onPrimary,
    secondary = LightPurrmodoroColors.secondary,
    tertiary = LightPurrmodoroColors.accentCoin,
    onTertiary = LightPurrmodoroColors.onAccent,
    background = LightPurrmodoroColors.background,
    onBackground = LightPurrmodoroColors.textPrimary,
    surface = LightPurrmodoroColors.surface,
    onSurface = LightPurrmodoroColors.textPrimary,
    surfaceVariant = LightPurrmodoroColors.surfaceSubtle,
    onSurfaceVariant = LightPurrmodoroColors.textSecondary,
    outline = LightPurrmodoroColors.border,
    error = LightPurrmodoroColors.errorSick,
    scrim = LightPurrmodoroColors.scrim
)

private val DarkMaterialColorScheme = darkColorScheme(
    primary = DarkPurrmodoroColors.primary,
    onPrimary = DarkPurrmodoroColors.onPrimary,
    secondary = DarkPurrmodoroColors.secondary,
    tertiary = DarkPurrmodoroColors.accentCoin,
    onTertiary = DarkPurrmodoroColors.onAccent,
    background = DarkPurrmodoroColors.background,
    onBackground = DarkPurrmodoroColors.textPrimary,
    surface = DarkPurrmodoroColors.surface,
    onSurface = DarkPurrmodoroColors.textPrimary,
    surfaceVariant = DarkPurrmodoroColors.surfaceSubtle,
    onSurfaceVariant = DarkPurrmodoroColors.textSecondary,
    outline = DarkPurrmodoroColors.border,
    error = DarkPurrmodoroColors.errorSick,
    scrim = DarkPurrmodoroColors.scrim
)

@Composable
fun PurrmodoroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkPurrmodoroColors else LightPurrmodoroColors
    val materialColorScheme = if (darkTheme) DarkMaterialColorScheme else LightMaterialColorScheme

    CompositionLocalProvider(
        LocalPurrmodoroColors provides colors,
        LocalPurrmodoroTypography provides DefaultPurrmodoroTypography,
        LocalPurrmodoroShapes provides DefaultPurrmodoroShapes,
        LocalPurrmodoroSpacing provides DefaultPurrmodoroSpacing
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = DefaultMaterialTypography,
            shapes = DefaultMaterialShapes,
            content = content
        )
    }
}
