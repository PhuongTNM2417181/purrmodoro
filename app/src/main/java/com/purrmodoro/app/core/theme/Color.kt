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
    val primary: Color,
    val secondary: Color,
    val accentCoin: Color,
    val errorSick: Color,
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
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF2EAE0),
    border = Color(0xFFE8DDD0),
    primary = Color(0xFFC85A32),
    secondary = Color(0xFF5E9A7E),
    accentCoin = Color(0xFFE6A119),
    errorSick = Color(0xFFD64F4F),
    textPrimary = Color(0xFF2D231E),
    textSecondary = Color(0xFF7A6A5F),
    onPrimary = Color(0xFFFFFFFF),
    onAccent = Color(0xFF2D231E),
    scrim = Color(0x802D231E),
    sickCatTint = Color(0xFF4B3F8F),
    rarityBasic = Color(0xFF8C7B70),
    rarityBasicBg = Color(0xFFF2EAE0),
    rarityEpic = Color(0xFF7B61B8),
    rarityEpicBg = Color(0xFFF0EAF8),
    rarityLegendary = Color(0xFFD99116),
    rarityLegendaryBg = Color(0xFFFCF3DF)
)

val DarkPurrmodoroColors = PurrmodoroColors(
    background = Color(0xFF1A1412),
    surface = Color(0xFF261E1B),
    surfaceSubtle = Color(0xFF332924),
    border = Color(0xFF4A3C35),
    primary = Color(0xFFE8825C),
    secondary = Color(0xFF76B89A),
    accentCoin = Color(0xFFF2B84B),
    errorSick = Color(0xFFE86B6B),
    textPrimary = Color(0xFFF5EDE6),
    textSecondary = Color(0xFFB5A59A),
    onPrimary = Color(0xFF1A1412),
    onAccent = Color(0xFF1A1412),
    scrim = Color(0xA6000000),
    sickCatTint = Color(0xFF6859B8),
    rarityBasic = Color(0xFFB5A59A),
    rarityBasicBg = Color(0xFF332924),
    rarityEpic = Color(0xFFB29CE8),
    rarityEpicBg = Color(0xFF2E2640),
    rarityLegendary = Color(0xFFF2B84B),
    rarityLegendaryBg = Color(0xFF3D3018)
)

internal val LocalPurrmodoroColors = staticCompositionLocalOf { LightPurrmodoroColors }
