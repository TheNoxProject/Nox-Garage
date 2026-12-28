package com.noxproject.noxgarage.ui.components

import com.noxproject.noxgarage.i18n.tr
import android.graphics.BitmapFactory
import com.noxproject.noxgarage.domain.paint.PaintSampler
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.noxproject.noxgarage.ui.theme.PaintPresets

/** The main colour of the vehicle in the photo. */
private fun accentFrom(path: String): Int? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 200) sample *= 2
    val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return PaintSampler.dominant(pixels, bitmap.width, bitmap.height)
}

private fun hsvOf(color: Int) = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }

/** Reports the position inside the box as fractions, and keeps the page from scrolling meanwhile. */
@Composable
private fun DragPad(modifier: Modifier, onPick: (Float, Float) -> Unit, draw: @Composable () -> Unit) {
    val pick by rememberUpdatedState(onPick)
    Box(modifier.pointerInput(Unit) {
        awaitEachGesture {
            fun report(p: Offset) = pick((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
            val down = awaitFirstDown()
            down.consume()
            report(down.position)
            drag(down.id) { report(it.position); it.consume() }
        }
    }) { draw() }
}

/** Any colour: a shade square, a hue bar, a hex box, and a few shortcuts. */
@Composable
fun PaintPicker(color: Int, photo: String? = null, onChange: (Int) -> Unit) {
    // Hue is kept here because it is lost once a colour turns grey or black.
    var keptHue by rememberSaveable { mutableFloatStateOf(hsvOf(color)[0]) }
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    val hsv = hsvOf(color)
    val saturation = hsv[1]
    val value = hsv[2]
    val hue = if (saturation > 0.02f && value > 0.02f) hsv[0] else keptHue
    fun set(h: Float, s: Float, v: Float) {
        keptHue = h
        typed = null
        onChange(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DragPad(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = tr("Shade", "हल्का-गहरा") },
            { x, y -> set(hue, x, 1f - y) }) {
            Canvas(Modifier.fillMaxWidth().height(180.dp)) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val at = Offset(saturation * size.width, (1f - value) * size.height)
                drawCircle(Color.Black, 11.dp.toPx(), at, style = Stroke(4.dp.toPx()))
                drawCircle(Color.White, 11.dp.toPx(), at, style = Stroke(2.dp.toPx()))
            }
        }
        DragPad(Modifier.fillMaxWidth().height(32.dp).semantics { contentDescription = tr("Hue", "रंग") },
            { x, _ -> set(x * 359.9f, saturation.coerceAtLeast(0.05f), value.coerceAtLeast(0.05f)) }) {
            Canvas(Modifier.fillMaxWidth().height(32.dp)) {
                drawRect(Brush.horizontalGradient(List(7) { Color.hsv(it * 60f % 360f, 1f, 1f) }))
                val x = hue / 360f * size.width
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 4.dp.toPx())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(Color(color)).border(1.dp, Color.Gray))
            OutlinedTextField(
                value = typed ?: "%06X".format(color and 0xFFFFFF),
                onValueChange = { text ->
                    val clean = text.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                    typed = clean
                    if (clean.length == 6) {
                        val next = 0xFF000000.toInt() or clean.toInt(16)
                        keptHue = hsvOf(next)[0]
                        onChange(next)
                    }
                },
                label = { Text(tr("Colour code (hex code)", "रंग का कोड (hex code)")) }, prefix = { Text("#") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        OutlinedButton(enabled = photo != null, onClick = {
            photo?.let(::accentFrom)?.let { keptHue = hsvOf(it)[0]; typed = null; onChange(it) }
        }) { Text(if (photo == null) tr("Add a photo to pick its colour", "फ़ोटो लगाएँ, फिर उससे रंग चुनें") else tr("Pick colour from photo", "फ़ोटो से रंग चुनें")) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            val shortcuts = PaintPresets.map { it.first to it.second } +
                (tr("Black", "काला") to Color(0xFF15151A).toArgb())
            shortcuts.forEach { (label, preset) ->
                Box(
                    Modifier.size(40.dp).clickable { keptHue = hsvOf(preset)[0]; typed = null; onChange(preset) }
                        .semantics { contentDescription = label }
                        .padding(4.dp).background(Color(preset), CircleShape).border(1.dp, Color.Gray, CircleShape)
                )
            }
        }
    }
}
