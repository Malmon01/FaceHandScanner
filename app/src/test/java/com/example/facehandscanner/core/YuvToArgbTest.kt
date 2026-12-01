package com.example.facehandscanner.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer

class YuvToArgbTest {
    private fun plane(bytes: Int, rowStride: Int, pixelStride: Int, fill: (Int) -> Int) =
        CameraFramePlane(ByteBuffer.wrap(ByteArray(bytes) { fill(it).toByte() }), rowStride, pixelStride)

    @Test fun greyAndPrimariesConvert() {
        // 4x2 frame; Y row stride 6 (padding), chroma interleaved (pixel stride 2) like most phones.
        val y = plane(12, 6, 1) { if (it % 6 < 4) 126 else 0 }       // mid grey luma
        val u = plane(8, 4, 2) { 128 }; val v = plane(8, 4, 2) { 128 } // no colour
        val grey = YuvToArgb.convert(4, 2, y, u, v)
        val expected = ((126 - 16) * 1.164f).toInt()
        for (px in grey) { assertEquals(expected, (px shr 16) and 255); assertEquals(expected, (px shr 8) and 255); assertEquals(expected, px and 255) }
        // Strong V (red) on luma 81 -> red channel well above blue.
        val red = YuvToArgb.convert(4, 2, plane(12, 6, 1) { 81 }, plane(8, 4, 2) { 90 }, plane(8, 4, 2) { 240 })[0]
        assert(((red shr 16) and 255) > 200 && (red and 255) < 40) { "red=${Integer.toHexString(red)}" }
    }

    @Test fun fixedPointMatchesFloatReferenceOnRandomFrames() {
        // F2: the fast version must stay within 2 levels of the plain float formula, with padded strides.
        val rnd = java.util.Random(7); val w = 33; val h = 17; val cw = 17; val ch = 9
        val y = plane(40 * h, 40, 1) { rnd.nextInt(256) }
        val u = plane(40 * ch, 40, 2) { rnd.nextInt(256) }; val v = plane(40 * ch, 40, 2) { rnd.nextInt(256) }
        val got = YuvToArgb.convert(w, h, y, u, v)
        fun b(p: CameraFramePlane, i: Int) = p.buffer.get(i).toInt() and 255
        for (row in 0 until h) for (col in 0 until w) {
            val yy = (b(y, row * 40 + col) - 16).coerceAtLeast(0) * 1.164f
            val d = b(u, (row / 2) * 40 + (col / 2) * 2) - 128f; val e = b(v, (row / 2) * 40 + (col / 2) * 2) - 128f
            val r = (yy + 1.596f * e).toInt().coerceIn(0, 255); val g = (yy - 0.813f * e - 0.391f * d).toInt().coerceIn(0, 255)
            val bl = (yy + 2.018f * d).toInt().coerceIn(0, 255); val px = got[row * w + col]
            assert(kotlin.math.abs(((px shr 16) and 255) - r) <= 2 && kotlin.math.abs(((px shr 8) and 255) - g) <= 2 &&
                kotlin.math.abs((px and 255) - bl) <= 2) { "row=$row col=$col" }
        }
        assertEquals(cw, (w + 1) / 2)
    }
}
