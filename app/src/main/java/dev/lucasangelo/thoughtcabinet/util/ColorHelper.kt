@file:Suppress("NOTHING_TO_INLINE")

package dev.lucasangelo.thoughtcabinet.util

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun overlayTransparencyColor(): Color = MaterialTheme.colorScheme.background.copy(if (isSystemInDarkTheme()) 0.75f else 0f)

@Composable
fun Color.adaptToTheme(): Color = adaptToTheme(isSystemInDarkTheme())

fun Color.adaptToTheme(isDarkTheme: Boolean): Color {
    if (red == green && green == blue) {
        val shouldInvert = if (isDarkTheme) red > 0.5f else red < 0.5f
        return if (shouldInvert) copy(red = 1f - red, green = 1f - green, blue = 1f - blue) else this
    }
    return if (isDarkTheme) darken() else lighten()
}

inline fun Color.darken(darkenBy: Float = 0.5f): Color {
    val multiplier = 1f - darkenBy
    return copy(
        red = (red * multiplier).coerceIn(0f, 1f),
        green = (green * multiplier).coerceIn(0f, 1f),
        blue = (blue * multiplier).coerceIn(0f, 1f),
        alpha = alpha
    )
}

inline fun Color.lighten(lightenBy: Float = 0.75f): Color {
    return copy(
        red = (red + (1f - red) * lightenBy).coerceIn(0f, 1f),
        green = (green + (1f - green) * lightenBy).coerceIn(0f, 1f),
        blue = (blue + (1f - blue) * lightenBy).coerceIn(0f, 1f),
        alpha = alpha
    )
}