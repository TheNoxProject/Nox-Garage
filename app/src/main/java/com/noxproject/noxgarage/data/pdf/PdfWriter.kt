package com.noxproject.noxgarage.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import com.noxproject.noxgarage.domain.pdf.Line
import com.noxproject.noxgarage.domain.pdf.Style
import java.io.File

/** Lays the lines out on A4 pages, with the vehicle's photo on the first. */
object PdfWriter {
    private const val WIDTH = 595
    private const val HEIGHT = 842
    private const val MARGIN = 44f

    fun write(context: Context, name: String, lines: List<Line>, photo: String?): File {
        val folder = File(context.cacheDir, "dossier").apply { deleteRecursively(); mkdirs() }
        val file = File(folder, name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "vehicle" } + " summary.pdf")
        val document = PdfDocument()
        try {
            var number = 1
            fun start() = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, number++).create())
            var page = start()
            var y = MARGIN
            var canvas: Canvas = page.canvas

            photo?.let(::load)?.let { image ->
                val scale = minOf((WIDTH - 2 * MARGIN) / image.width, 220f / image.height)
                val w = image.width * scale
                val h = image.height * scale
                val left = (WIDTH - w) / 2
                canvas.drawBitmap(image, null, RectF(left, y, left + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG))
                y += h + 20
            }

            lines.forEach { line ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (line.style == Style.SMALL) Color.DKGRAY else Color.BLACK
                    textSize = when (line.style) { Style.TITLE -> 26f; Style.HEADING -> 15f; Style.BODY -> 11.5f; Style.SMALL -> 9.5f }
                    if (line.style == Style.TITLE || line.style == Style.HEADING) typeface = Typeface.DEFAULT_BOLD
                }
                if (line.style == Style.HEADING) y += 14
                var rest = line.text.replace('\n', ' ')
                do {
                    var count = paint.breakText(rest, true, WIDTH - 2 * MARGIN, null).coerceAtLeast(1)
                    if (count < rest.length) rest.lastIndexOf(' ', count).takeIf { it > 0 }?.let { count = it }
                    val height = paint.textSize * 1.5f
                    if (y + height > HEIGHT - MARGIN) {
                        document.finishPage(page)
                        page = start()
                        canvas = page.canvas
                        y = MARGIN
                    }
                    y += height
                    canvas.drawText(rest.take(count), MARGIN, y, paint)
                    rest = rest.drop(count).trimStart()
                } while (rest.isNotEmpty())
            }
            document.finishPage(page)
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return file
    }

    /** ImageDecoder applies the camera's rotation; a photo that can't be read is left out. */
    private fun load(path: String): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(path))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 1200))
        } else BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })
    }.getOrNull()
}
