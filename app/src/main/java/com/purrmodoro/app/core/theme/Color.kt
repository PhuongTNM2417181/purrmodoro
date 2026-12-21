package com.purrmodoro.app.core.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class PurrmodoroColors(
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val inkBorder: Color,
    val surfaceLedge: Color,
    val primary: Color,
    val secondary: Color,
    val breakAccent: Color,
    val accentCoin: Color,
    val errorSick: Color,
    val hudStreak: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onPrimary: Color,
    val onAccent: Color,
    val scrim: Color,
    val sickCatTint: Color,
    val rarityBasic: Color,
    val rarityBasicBg: Color,
    val rarityEpic: Color,
    val rarityEpicBg: Color,
    val rarityLegendary: Color,
    val rarityLegendaryBg: Color
)

val LightPurrmodoroColors = PurrmodoroColors(
    background = Color(0xFFFAF7F2),
    surface = Color(0xFFFFFDF9),
    surfaceSubtle = Color(0xFFEFE8DC),
    border = Color(0xFFD8CCC0),
    inkBorder = Color(0xFF2D231E),
    surfaceLedge = Color(0xFF2D231E),
    primary = Color(0xFFB86B77),
    secondary = Color(0xFF688255),
    breakAccent = Color(0xFF4F7D9E),
    accentCoin = Color(0xFFE2B455),
    errorSick = Color(0xFFC94F42),
    hudStreak = Color(0xFFE8853D),
    textPrimary = Color(0xFF2D231E),
    textSecondary = Color(0xFF7A6A5F),
    onPrimary = Color(0xFFFFFDF9),
    onAccent = Color(0xFF2D231E),
    scrim = Color(0x802D231E),
    sickCatTint = Color(0xFF4B3F8F),
    rarityBasic = Color(0xFF7A6A5F),
    rarityBasicBg = Color(0xFFEFE8DC),
    rarityEpic = Color(0xFF7B61B8),
    rarityEpicBg = Color(0xFFECE5F8),
    rarityLegendary = Color(0xFFC98A1A),
    rarityLegendaryBg = Color(0xFFFBF0D3)
)

val DarkPurrmodoroColors = PurrmodoroColors(
    background = Color(0xFF231B18),
    surface = Color(0xFF312622),
    surfaceSubtle = Color(0xFF3E312B),
    border = Color(0xFF4D3F37),
    inkBorder = Color(0xFF0F0B0A),
    surfaceLedge = Color(0xFF0F0B0A),
    primary = Color(0xFFD68894),
    secondary = Color(0xFF85A36E),
    breakAccent = Color(0xFF79A8C9),
    accentCoin = Color(0xFFF0C466),
    errorSick = Color(0xFFE36D60),
    hudStreak = Color(0xFFF29A52),
    textPrimary = Color(0xFFF5EDE6),
    textSecondary = Color(0xFFB5A59A),
    onPrimary = Color(0xFF1A1412),
    onAccent = Color(0xFF1A1412),
    scrim = Color(0xA6000000),
    sickCatTint = Color(0xFF6859B8),
    rarityBasic = Color(0xFFB5A59A),
    rarityBasicBg = Color(0xFF3E312B),
    rarityEpic = Color(0xFFB29CE8),
    rarityEpicBg = Color(0xFF2E2640),
    rarityLegendary = Color(0xFFF0C466),
    rarityLegendaryBg = Color(0xFF3D3018)
)

internal val LocalPurrmodoroColors = staticCompositionLocalOf { LightPurrmodoroColors }
