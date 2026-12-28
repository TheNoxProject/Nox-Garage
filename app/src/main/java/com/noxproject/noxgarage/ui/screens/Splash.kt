package com.noxproject.noxgarage.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import com.noxproject.noxgarage.R

private const val LENGTH = 2400

// Milliseconds to brightness: two quick dipper flashes, then the lamps settle on.
private val lamps = listOf(
    0 to 0f, 500 to 0f, 535 to 1f, 670 to 1f, 720 to 0.35f, 820 to 0f,
    930 to 0f, 965 to 1f, 1100 to 1f, 1150 to 0.35f, 1250 to 0f,
    1500 to 0f, 1850 to 1f, LENGTH to 1f,
)
// The glare only exists while flashing.
private val glare = listOf(
    0 to 0f, 500 to 0f, 535 to 1f, 670 to 0.75f, 750 to 0f,
    930 to 0f, 965 to 1f, 1100 to 0.75f, 1180 to 0f, LENGTH to 0f,
)

private fun List<Pair<Int, Float>>.at(time: Float): Float {
    val next = indexOfFirst { it.first >= time }
    if (next <= 0) return if (next == 0) first().second else last().second
    val (t0, v0) = this[next - 1]
    val (t1, v1) = this[next]
    return v0 + (v1 - v0) * (time - t0) / (t1 - t0)
}

private fun DrawScope.layer(image: ImageBitmap, alpha: Float, mode: BlendMode = BlendMode.Plus) {
    if (alpha > 0f) drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = alpha, blendMode = mode)
}

/** The car emerges from black and flashes its headlights. A tap skips it. */
@Composable
fun Splash(onDone: () -> Unit) {
    val body = ImageBitmap.imageResource(R.drawable.splash_body)
    val lit = ImageBitmap.imageResource(R.drawable.splash_lamps)
    val bloom = ImageBitmap.imageResource(R.drawable.splash_bloom)
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        time.animateTo(LENGTH.toFloat(), tween(LENGTH, easing = LinearEasing))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDone),
        Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(body.width.toFloat() / body.height)) {
            val now = time.value
            layer(body, (now / 400f).coerceIn(0f, 1f), BlendMode.SrcOver)
            layer(lit, lamps.at(now))
            layer(bloom, glare.at(now))
        }
    }
}
