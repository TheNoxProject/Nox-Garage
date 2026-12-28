package com.noxproject.noxgarage.ui.theme

import com.noxproject.noxgarage.i18n.tr
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.R

val Charcoal = Color(0xFF0F0F12)
val Hairline = Color(0xFF26262C)
val Muted = Color(0xFF8B8B93)
val Soft = Color(0xFFA5A5AD)
val Warn = Color(0xFFD9A441)

val Saira = FontFamily(
    Font(R.font.saira_400, FontWeight.Normal),
    Font(R.font.saira_500, FontWeight.Medium),
    Font(R.font.saira_700, FontWeight.Bold),
    Font(R.font.saira_800, FontWeight.ExtraBold),
)

val PaintPresets get() = listOf(
    tr("Amber", "नारंगी") to 0xFFFF8A3D.toInt(),
    tr("Crimson", "लाल") to 0xFFE0525C.toInt(),
    tr("Blue", "नीला") to 0xFF6E9BC4.toInt(),
    tr("Green", "हरा") to 0xFF46B57C.toInt(),
    tr("Silver", "सिल्वर") to 0xFFC9CDD3.toInt(),
    tr("Pearl white", "सफ़ेद") to 0xFFF4F4F1.toInt(),
)

/** Lightens very dark paints so text and borders stay visible on black. */
fun Color.readable(): Color {
    var color = this
    var step = 0
    while (color.luminance() < 0.14f && step++ < 20) color = lerp(color, Color.White, 0.08f)
    return color
}

private fun TextStyle.saira() = copy(fontFamily = Saira)

private val NoxType = Typography().run {
    copy(
        displayLarge = displayLarge.saira(), displayMedium = displayMedium.saira(), displaySmall = displaySmall.saira(),
        headlineLarge = headlineLarge.saira(), headlineMedium = headlineMedium.saira(), headlineSmall = headlineSmall.saira(),
        titleLarge = titleLarge.saira(), titleMedium = titleMedium.saira(), titleSmall = titleSmall.saira(),
        bodyLarge = bodyLarge.saira(), bodyMedium = bodyMedium.saira(), bodySmall = bodySmall.saira(),
        labelLarge = labelLarge.saira(), labelMedium = labelMedium.saira(), labelSmall = labelSmall.saira(),
    )
}

@Composable
fun NoxTheme(paint: Color = Color(PaintPresets[0].second), content: @Composable () -> Unit) {
    val accent = paint.readable()
    val onAccent = if (accent.luminance() > 0.18f) Color.Black else Color.White
    val square = RoundedCornerShape(4.dp)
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
        typography = NoxType,
        shapes = Shapes(extraSmall = square, small = square, medium = square),
        content = content,
    )
}
