package com.noxproject.noxgarage.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val Charcoal = Color(0xFF0F0F12)
val Hairline = Color(0xFF26262C)
val Muted = Color(0xFF8B8B93)
val Warn = Color(0xFFD9A441)

val PaintPresets = listOf(
    "Titanium Grey" to 0xFF9AA0A8.toInt(),
    "Crimson Red" to 0xFFC0303C.toInt(),
    "Gunmetal Blue" to 0xFF5B7C99.toInt(),
    "Racing Green" to 0xFF2E8B57.toInt(),
    "Amber Gold" to 0xFFD4A017.toInt(),
    "Burnt Orange" to 0xFFC8601E.toInt(),
)

@Composable
fun NoxTheme(accent: Color = Color(PaintPresets[0].second), content: @Composable () -> Unit) {
    val onAccent = if (accent.luminance() > 0.3f) Color.Black else Color.White
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = accent, onPrimaryContainer = onAccent,
            secondaryContainer = accent.copy(alpha = 0.28f), onSecondaryContainer = Color.White,
            background = Color.Black, onBackground = Color.White,
            surface = Color.Black, onSurface = Color.White, onSurfaceVariant = Muted,
            surfaceContainer = Charcoal, surfaceContainerHigh = Charcoal,
            surfaceContainerHighest = Color(0xFF141418),
            outline = Hairline, outlineVariant = Hairline,
        ),
        content = content,
    )
}
