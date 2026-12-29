package com.arpit.safewalk.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Navy = Color(0xFF0B1020)
val Surface = Color(0xFF121A2E)
val SurfaceVariant = Color(0xFF1B2540)
val SafeGreen = Color(0xFF7BD389)
val Amber = Color(0xFFFFB84D)
val Danger = Color(0xFFFF6B6B)
val TextPrimary = Color(0xFFEEF2FF)
val TextMuted = Color(0xFF9AA6C4)

private val DarkColors = darkColorScheme(
    primary = SafeGreen,
    onPrimary = Navy,
    secondary = Amber,
    onSecondary = Navy,
    tertiary = Amber,
    error = Danger,
    onError = Navy,
    background = Navy,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextMuted,
    outline = Color(0xFF2A3658),
)

@Composable
fun SafeWalkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
