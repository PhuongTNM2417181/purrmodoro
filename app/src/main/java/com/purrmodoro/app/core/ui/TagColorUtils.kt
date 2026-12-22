package com.purrmodoro.app.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared Compose helper for parsing custom Tag hex strings (#RRGGBB / #AARRGGBB)
 * and picking WCAG-contrasting text colors across Light Warm Cream & Dark Espresso themes.
 */
object TagColorUtils {
    private val HEX_REGEX = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
    private val DARK_INK = Color(0xFF1A1412)
    private val LIGHT_CREAM = Color(0xFFFFFDF9)
    private val colorCache = ConcurrentHashMap<String, Color>()

    fun parseTagHexColor(hex: String): Color? {
        val trimmed = hex.trim()
        colorCache[trimmed]?.let { return it }
        if (!HEX_REGEX.matches(trimmed)) return null
        val rawHex = trimmed.substring(1)
        val argbHex = if (rawHex.length == 6) "FF$rawHex" else rawHex
        val argb = argbHex.toLongOrNull(16) ?: return null
        val parsed = Color(argb)
        colorCache[trimmed] = parsed
        return parsed
    }

    fun contrastingTagTextColor(
        backgroundColor: Color,
        surfaceColor: Color = LIGHT_CREAM
    ): Color {
        val composited = if (backgroundColor.alpha < 1f) {
            backgroundColor.compositeOver(surfaceColor)
        } else {
            backgroundColor
        }
        return if (composited.luminance() > 0.36f) DARK_INK else LIGHT_CREAM
    }
}
