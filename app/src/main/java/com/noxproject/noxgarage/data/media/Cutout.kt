package com.noxproject.noxgarage.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.noxproject.noxgarage.i18n.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Cuts the vehicle out of its photo, on the phone. The cutting tool belongs to Google Play services,
 * which downloads it once; the photo itself is never sent anywhere.
 */
object Cutout {
    private const val PREFIX = "media_cut_"
    private const val LARGEST = 1600

    fun isCutout(path: String) = File(path).name.startsWith(PREFIX)

    /** Writes a new see-through PNG and leaves the original alone. Throws with a message to show. */
    suspend fun remove(context: Context, path: String, offline: Boolean): String {
        val segmenter = SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()
        )
        try {
            val modules = ModuleInstall.getClient(context)
            suspend fun ready() = modules.areModulesAvailable(segmenter).await().areModulesAvailable()
            if (!ready()) {
                check(!offline) {
                    tr(
                        "The first time needs internet. Turn off Offline Only Mode (no internet) and try again.",
                        "पहली बार इंटरनेट चाहिए। “सिर्फ़ ऑफ़लाइन” (बिना इंटरनेट) बंद करके दोबारा कोशिश करें।",
                    )
                }
                modules.installModules(ModuleInstallRequest.newBuilder().addApi(segmenter).build()).await()
                var waited = 0
                while (!ready()) {
                    check(waited++ < 90) {
                        tr(
                            "The tool is still downloading. Check the internet and try again in a few minutes.",
                            "टूल अभी डाउनलोड हो रहा है। इंटरनेट जाँचें और कुछ मिनट बाद दोबारा कोशिश करें।",
                        )
                    }
                    delay(1000)
                }
            }
            val found = segmenter.process(InputImage.fromBitmap(load(path), 0)).await().foregroundBitmap
            val cut = checkNotNull(found?.let(::trim)) {
                tr("Couldn't find the vehicle in this photo.", "इस फ़ोटो में गाड़ी पहचान में नहीं आई।")
            }
            val file = File(context.filesDir, "$PREFIX${UUID.randomUUID()}.png")
            file.outputStream().use { cut.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return file.absolutePath
        } finally {
            segmenter.close()
        }
    }

    /** The photo the right way up and no bigger than needed. */
    private fun load(path: String): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(File(path))) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = minOf(1f, LARGEST.toFloat() / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            }.copy(Bitmap.Config.ARGB_8888, false)
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > LARGEST) sample *= 2
        val bitmap = checkNotNull(BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })) {
            tr("Couldn't read that photo.", "यह फ़ोटो पढ़ी नहीं जा सकी।")
        }
        val turn = when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(turn) }, true)
    }

    /** Crops away the empty space around what was kept, or null if nothing was. */
    private fun trim(bitmap: Bitmap): Bitmap? {
        val row = IntArray(bitmap.width)
        var left = bitmap.width
        var right = -1
        var top = -1
        var bottom = -1
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in row.indices) if ((row[x] ushr 24) > 24) {
                if (top < 0) top = y
                bottom = y
                if (x < left) left = x
                if (x > right) right = x
            }
        }
        return if (top < 0) null else Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1)
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { waiting ->
        addOnSuccessListener { waiting.resume(it) }
        addOnFailureListener { waiting.resumeWithException(it) }
        addOnCanceledListener { waiting.cancel() }
    }
}
