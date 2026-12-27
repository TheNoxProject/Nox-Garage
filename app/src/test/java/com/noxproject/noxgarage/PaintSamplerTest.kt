package com.noxproject.noxgarage

import com.noxproject.noxgarage.domain.paint.PaintSampler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaintSamplerTest {
    private fun picture(back: Int, vararg parts: Pair<Int, Int>): IntArray {
        val pixels = IntArray(100 * 100) { back }
        var at = 100 * 20
        parts.forEach { (colour, count) -> repeat(count) { pixels[at++] = colour } }
        return pixels
    }

    private val body = 0xFF3C3E3B.toInt()
    private val red = 0xFFD02020.toInt()

    @Test fun bodyBeatsASmallBrightDetail() {
        val pixels = picture(0, body to 3000, red to 200)
        assertEquals(body, PaintSampler.dominant(pixels, 100, 100))
    }

    @Test fun plainBackdropIsIgnored() {
        val pixels = picture(0xFFFFFFFF.toInt(), red to 2500)
        assertEquals(red, PaintSampler.dominant(pixels, 100, 100))
    }

    @Test fun emptyPictureGivesNothing() {
        assertNull(PaintSampler.dominant(IntArray(100), 10, 10))
    }
}
