package com.noxproject.noxgarage.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val body = PathParser().parsePathString(
    "M18 122 L22 92 Q30 82 62 76 L102 40 Q112 30 132 30 L220 30 Q250 32 282 68 L308 74 Q324 80 324 98 L322 122 Z"
).toPath()
private val glass = PathParser().parsePathString(
    "M82 76 L112 44 Q118 39 132 39 L170 39 L170 76 Z M180 39 L218 39 Q240 40 262 72 L180 76 Z"
).toPath()
private val bikeFrame = PathParser().parsePathString(
    "M78 118 L128 70 L212 74 L236 118 L152 122 Z"
).toPath()
private val bikeTank = PathParser().parsePathString(
    "M132 70 Q160 38 204 52 L214 74 Z M80 66 L132 62 L134 78 L96 80 Z"
).toPath()

private fun DrawScope.wheel(x: Float) {
    drawCircle(Color.Black, 27f, Offset(x, 124f))
    drawCircle(Color(0xFF4A4A52), 27f, Offset(x, 124f), style = Stroke(7f))
}

/** A generic side profile in the vehicle's paint, used until there is a photo. */
@Composable
fun Silhouette(paint: Color, twoWheeler: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().aspectRatio(342f / 170f)) {
        val factor = size.width / 342f
        scale(factor, factor, pivot = Offset.Zero) {
            drawOval(paint.copy(alpha = 0.22f), Offset(6f, 132f), Size(330f, 28f))
            if (twoWheeler) {
                wheel(78f); wheel(262f)
                drawPath(bikeFrame, paint)
                drawPath(bikeTank, paint)
                drawPath(bikeFrame, Color(0xFF6A6A72), style = Stroke(1.5f))
                drawPath(bikeTank, Color(0xFF6A6A72), style = Stroke(1.5f))
                drawLine(paint, Offset(262f, 124f), Offset(214f, 48f), 9f, StrokeCap.Round)
                drawLine(Color.White, Offset(214f, 48f), Offset(196f, 34f), 6f, StrokeCap.Round)
            } else {
                drawPath(body, paint)
                // An edge keeps black and very dark paints visible.
                drawPath(body, Color(0xFF6A6A72), style = Stroke(1.5f))
                drawPath(glass, Color(0xFF050507))
                wheel(86f); wheel(260f)
            }
        }
    }
}

/** The speedometer on the welcome screen. */
@Composable
fun Dial(accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().aspectRatio(334f / 208f)) {
        val factor = size.width / 334f
        scale(factor, factor, pivot = Offset.Zero) {
            val topLeft = Offset(27f, 14f)
            val box = Size(280f, 280f)
            drawArc(Color(0xFF1C1C22), 158f, 224f, false, topLeft, box, style = Stroke(18f))
            drawArc(accent, 158f, 224f, false, topLeft, box,
                style = Stroke(18f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 11f))))
            drawLine(Color.White, Offset(167f, 154f), Offset(252f, 80f), 4f, StrokeCap.Round)
            drawCircle(Color.Black, 12f, Offset(167f, 154f))
            drawCircle(accent, 12f, Offset(167f, 154f), style = Stroke(4f))
        }
    }
}

@Composable
fun BigButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(4.dp),
        modifier = modifier.fillMaxWidth().height(56.dp),
    ) { Text(label, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge) }
}
