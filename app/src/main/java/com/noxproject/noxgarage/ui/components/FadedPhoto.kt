package com.noxproject.noxgarage.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.noxproject.noxgarage.data.media.Cutout
import java.io.File

/** The whole photo, never cropped, with its edges melting into the background. */
@Composable
fun FadedPhoto(path: String, description: String?, modifier: Modifier) {
    // A photo with its background removed has its own edges, so nothing is faded away.
    val cutout = Cutout.isCutout(path)
    var ratio by remember(path) { mutableStateOf<Float?>(null) }
    Box(modifier, Alignment.Center) {
        // Sized to the picture itself, so the fade falls on its real edges.
        val shape = ratio?.let { Modifier.aspectRatio(it) } ?: Modifier.fillMaxSize()
        AsyncImage(
            File(path), description,
            shape
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    if (cutout) return@drawWithContent
                    val stops = arrayOf(0f to Color.Transparent, 0.14f to Color.Black, 0.86f to Color.Black, 1f to Color.Transparent)
                    drawRect(Brush.horizontalGradient(*stops), blendMode = BlendMode.DstIn)
                    drawRect(Brush.verticalGradient(*stops), blendMode = BlendMode.DstIn)
                },
            contentScale = ContentScale.Fit,
            onSuccess = {
                val image = it.result.drawable
                if (image.intrinsicWidth > 0 && image.intrinsicHeight > 0) {
                    ratio = image.intrinsicWidth.toFloat() / image.intrinsicHeight
                }
            },
        )
    }
}
