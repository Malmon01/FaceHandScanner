package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.roundToInt

class FacePixelSamplingTest {
    @Test fun parserInputMatchesOriginalFloatValuesForFractionalCrop() {
        val pixels = object : FacePixelSource {
            override val width = 29
            override val height = 23
            override fun rgb(x: Int, y: Int) = ((x * 19739 + y * 64781) xor (x * y * 3559)) and 0xFFFFFF
        }
        val crop = FacePixelRegion(3, 2, 27, 22)
        val size = FaceHatParsingInput.SIZE
        val actual = FaceHatParsingInput.tensor(pixels, crop)
        val means = floatArrayOf(.485f, .456f, .406f)
        val deviations = floatArrayOf(.229f, .224f, .225f)
        for (y in 0 until size) for (x in 0 until size) {
            val sx = (crop.left + (x + .5f) * crop.width() / size - .5f)
                .coerceIn(crop.left.toFloat(), (crop.right - 1).toFloat())
            val sy = (crop.top + (y + .5f) * crop.height() / size - .5f)
                .coerceIn(crop.top.toFloat(), (crop.bottom - 1).toFloat())
            val x0 = sx.toInt()
            val y0 = sy.toInt()
            val x1 = minOf(x0 + 1, crop.right - 1)
            val y1 = minOf(y0 + 1, crop.bottom - 1)
            val dx = sx - x0
            val dy = sy - y0
            for (channel in 0..2) {
                fun value(px: Int, py: Int) = ((pixels.rgb(px, py) ushr (16 - channel * 8)) and 255).toFloat()
                val top = value(x0, y0) * (1 - dx) + value(x1, y0) * dx
                val bottom = value(x0, y1) * (1 - dx) + value(x1, y1) * dx
                val scaled = (top * (1 - dy) + bottom * dy) / 255f
                val quantized = (scaled * 255f).roundToInt().coerceIn(0, 255) / 255f
                val expected = (quantized - means[channel]) / deviations[channel]
                assertEquals(expected.toBits(), actual[channel * size * size + y * size + x].toBits())
            }
        }
    }

    @Test fun areaAverageRemovesCheckerboardAliasAndPreservesRgb() {
        val pixels = object : FacePixelSource {
            override val width = 8
            override val height = 8
            override fun rgb(x: Int, y: Int) = if ((x + y) % 2 == 0) 0xFF0000 else 0x0000FF
        }
        val t = FacePixelSampling.accessoryTensor(pixels, FacePixelRegion(0, 0, 8, 8), 2)
        for (i in 0..3) {
            assertEquals(128f / 255, t[i], .00001f)
            assertEquals(0f, t[4 + i], .00001f)
            assertEquals(128f / 255, t[8 + i], .00001f)
        }
    }
    @Test fun areaAverageWeightsFractionalEdgesInsideCrop() {
        val pixels = object : FacePixelSource {
            override val width = 7
            override val height = 5
            override fun rgb(x: Int, y: Int): Int { val v = x * 30; return (v shl 16) or (v shl 8) or v }
        }
        val t = FacePixelSampling.accessoryTensor(pixels, FacePixelRegion(1, 1, 6, 4), 2)
        assertEquals(54f / 255, t[0], .00001f)
        assertEquals(126f / 255, t[1], .00001f)
    }
    @Test fun rectangularDetectorTensorAndRowCacheUseCurrentPixels() {
        var reads = 0
        val pixels = object : FacePixelSource {
            override val width = 2
            override val height = 2
            override fun rgb(x: Int, y: Int): Int { reads++; return if (y == 0) 0xFF0000 else 0x0000FF }
        }
        val t = FacePixelSampling.rgbTensor(pixels, FacePixelRegion(0, 0, 2, 2), 8, 4)
        assertEquals(3 * 8 * 4, t.size)
        assertEquals(1f, t[0], .00001f)
        assertEquals(0f, t[24], .00001f)
        assertEquals(1f, t[64 + 24], .00001f)
        assertEquals(4, reads)
    }
    @Test fun tensorPreservesRgbOrderAndNormalizesOnlyOnce() {
        val pixels = object : FacePixelSource {
            override val width = 48
            override val height = 48
            override fun rgb(x: Int, y: Int) = 0xFF8040
        }
        val t = FacePixelSampling.rgbTensor(pixels, FacePixelRegion(0, 0, 48, 48))
        assertEquals(3 * 48 * 48, t.size)
        for (i in 0 until 48 * 48) {
            assertEquals(1f, t[i], 0.00001f)
            assertEquals(128f / 255, t[48 * 48 + i], 0.00001f)
            assertEquals(64f / 255, t[2 * 48 * 48 + i], 0.00001f)
        }
    }
    @Test fun resizeUsesBilinearPixelCentersAndRespectsCrop() {
        val pixels = object : FacePixelSource {
            override val width = 4
            override val height = 4
            override fun rgb(x: Int, y: Int): Int {
                val v = x * 40 + y * 10
                return (v shl 16) or (v shl 8) or v
            }
        }
        val a = FacePixelSampling.rgbTensor(pixels, FacePixelRegion(0, 0, 4, 4), 2)
        assertEquals(25f / 255, a[0], 0.00001f)
        assertEquals(105f / 255, a[1], 0.00001f)
        val b = FacePixelSampling.rgbTensor(pixels, FacePixelRegion(1, 1, 3, 3), 1)
        assertEquals(75f / 255, b[0], 0.00001f)
    }
    @Test fun headRegionIncludesCrownAndRejectsTruncatedHead() {
        val face = FacePixelRegion(100, 100, 200, 250)
        val head = checkNotNull(FacePixelSampling.headCrop(face, 400, 400))
        assertTrue(head.top < face.top && head.left < face.left && head.right > face.right)
        assertNull(FacePixelSampling.headCrop(face.copy(top = 0), 400, 400))
        assertNull(FacePixelSampling.headCrop(face.copy(left = 0), 400, 400))
        assertNull(FacePixelSampling.headCrop(FacePixelRegion(100, 100, 120, 120), 400, 400))
    }
    @Test fun allRotationsMapEveryUprightPixelToOneRawPixelWithoutMirroring() {
        val rawWidth = 8; val rawHeight = 6
        for (rotation in listOf(0, 90, 180, 270)) {
            val width = if (rotation % 180 == 0) rawWidth else rawHeight
            val height = if (rotation % 180 == 0) rawHeight else rawWidth
            val mapped = mutableSetOf<Pair<Int, Int>>()
            for (y in 0 until height) for (x in 0 until width) {
                val p = FacePixelRotation.rawPoint(x, y, rawWidth, rawHeight, rotation)
                assertTrue(p.first in 0 until rawWidth && p.second in 0 until rawHeight)
                mapped += p
            }
            assertEquals(rawWidth * rawHeight, mapped.size)
        }
        assertEquals(0 to 0, FacePixelRotation.rawPoint(0, 0, 8, 6, 0))
        assertEquals(0 to 5, FacePixelRotation.rawPoint(0, 0, 8, 6, 90))
        assertEquals(7 to 5, FacePixelRotation.rawPoint(0, 0, 8, 6, 180))
        assertEquals(7 to 0, FacePixelRotation.rawPoint(0, 0, 8, 6, 270))
    }
}
