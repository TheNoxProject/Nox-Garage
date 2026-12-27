package com.noxproject.noxgarage.domain.paint

import kotlin.math.abs

/**
 * The colour covering most of the vehicle: the biggest group of similar pixels, ignoring
 * transparency and a plain backdrop. Very dark pixels (tyres, windows, shadow) count less.
 */
object PaintSampler {
    /** [pixels] are ARGB, row by row. Returns an opaque colour, or null if nothing is left. */
    fun dominant(pixels: IntArray, width: Int, height: Int): Int? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        val edge = ArrayList<Int>()
        for (x in 0 until width) { edge += pixels[x]; edge += pixels[(height - 1) * width + x] }
        for (y in 0 until height) { edge += pixels[y * width]; edge += pixels[y * width + width - 1] }
        val step = maxOf(1, edge.size / 100)
        val candidates = edge.filterIndexed { i, c -> i % step == 0 && opaque(c) }
        val backdrop = candidates.maxByOrNull { c -> edge.count { close(c, it) } }
            ?.takeIf { c -> edge.count { close(c, it) } > edge.size / 2 }

        // 8 levels per channel: [weight, red, green, blue] for each group.
        val groups = Array(512) { DoubleArray(4) }
        for (i in 0 until width * height) {
            val c = pixels[i]
            if (!opaque(c) || (backdrop != null && close(backdrop, c))) continue
            val r = c shr 16 and 255
            val g = c shr 8 and 255
            val b = c and 255
            val weight = if (maxOf(r, g, b) < 46) 0.35 else 1.0
            val group = groups[(r / 32) * 64 + (g / 32) * 8 + b / 32]
            group[0] += weight; group[1] += r * weight; group[2] += g * weight; group[3] += b * weight
        }

        // Shading spreads one paint over neighbouring groups, so score them together.
        fun around(k: Int) = (0 until 512).filter {
            abs(it / 64 - k / 64) <= 1 && abs(it / 8 % 8 - k / 8 % 8) <= 1 && abs(it % 8 - k % 8) <= 1
        }
        val best = (0 until 512).filter { groups[it][0] > 0 }
            .maxByOrNull { k -> around(k).sumOf { groups[it][0] } + groups[k][0] * 1e-6 } ?: return null
        val near = around(best)
        val total = near.sumOf { groups[it][0] }
        fun mean(channel: Int) = (near.sumOf { groups[it][channel] } / total).toInt()
        return (0xFF shl 24) or (mean(1) shl 16) or (mean(2) shl 8) or mean(3)
    }

    private fun opaque(c: Int) = (c ushr 24) >= 128

    private fun close(a: Int, b: Int) = opaque(a) == opaque(b) && (!opaque(a) ||
        abs((a shr 16 and 255) - (b shr 16 and 255)) + abs((a shr 8 and 255) - (b shr 8 and 255)) +
        abs((a and 255) - (b and 255)) < 40)
}
