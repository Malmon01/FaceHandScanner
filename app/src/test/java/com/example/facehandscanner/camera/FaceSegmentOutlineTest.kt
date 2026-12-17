package com.example.facehandscanner.camera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class FaceSegmentOutlineTest {
    private val portrait = FacePixelRegion(0, 0, 256, 256)
    private val outline = (0 until 32).map { i ->
        val angle = 2.0 * Math.PI * i / 32
        FaceEyePoint((128 + 70 * cos(angle)).toFloat(), (128 + 110 * sin(angle)).toFloat())
    }
    private val eyes = FaceEyeRegions.create(FaceEyePoint(80f, 80f), FaceEyePoint(176f, 80f), portrait, portrait)!!

    private fun labels(clothesInsideJawLeft: Boolean = false): ByteArray {
        val result = ByteArray(256 * 256) { FaceSegmentation.CLOTHES.toByte() }
        for (y in 0 until 256) for (x in 0 until 256) {
            val p = FaceEyePoint(x + .5f, y + .5f)
            val inside = inside(p, outline)
            val patch = clothesInsideJawLeft && x in 55..80 && y in 180..200
            if (inside) result[y * 256 + x] = FaceSegmentation.FACE_SKIN.toByte()
            if (patch) result[y * 256 + x] = FaceSegmentation.CLOTHES.toByte()
        }
        return result
    }

    private fun inside(p: FaceEyePoint, polygon: List<FaceEyePoint>): Boolean {
        var hit = false; var j = polygon.lastIndex
        for (i in polygon.indices) {
            val a = polygon[i]; val b = polygon[j]
            if ((a.y > p.y) != (b.y > p.y) && p.x < (b.x-a.x)*(p.y-a.y)/(b.y-a.y)+a.x) hit = !hit
            j = i
        }
        return hit
    }

    private fun measure(data: ByteArray, ring: List<FaceEyePoint>? = null) =
        checkNotNull(FaceSegmentMeasureRules.measure(data, portrait, eyes, ring))

    @Test fun noOutlineRetainsClothesRejection() {
        val m = measure(labels())
        assertTrue(m.jawLeft[FaceSegmentation.CLOTHES] > .30)
        assertEquals(FaceHairIssue.OUTLINE, FaceSegmentRules.issue(m))
        assertFalse(m.outlineUsed)
    }

    @Test fun outlineClipsCollarFromJawBoxes() {
        val m = measure(labels(), outline)
        assertTrue(m.jawLeft[FaceSegmentation.CLOTHES] <= .30)
        assertNull(FaceSegmentRules.issue(m))
        assertTrue(m.outlineUsed)
    }

    @Test fun clothesInsideOutlineStillReject() {
        val m = measure(labels(clothesInsideJawLeft = true), outline)
        assertEquals(FaceHairIssue.OUTLINE, FaceSegmentRules.issue(m))
        assertTrue(m.jawLeft[FaceSegmentation.CLOTHES] > .30)
    }

    @Test fun invalidOutlineMatchesUnclippedMeasurement() {
        val data = labels()
        val baseline = measure(data)
        val short = measure(data, outline.take(7))
        val nonFinite = measure(data, outline.toMutableList().also { it[0] = FaceEyePoint(Float.NaN, 0f) })
        assertArrayEquals(baseline.jawLeft, short.jawLeft, 0.0)
        assertArrayEquals(baseline.jawLeft, nonFinite.jawLeft, 0.0)
        assertEquals(FaceSegmentRules.issue(baseline), FaceSegmentRules.issue(short))
        assertEquals(FaceSegmentRules.issue(baseline), FaceSegmentRules.issue(nonFinite))
        assertFalse(short.outlineUsed); assertFalse(nonFinite.outlineUsed)
    }

    @Test fun sparseClippedJawFallsBackToUnclippedHistogram() {
        val data = labels()
        val baseline = measure(data)
        val tiny = listOf(FaceEyePoint(80f, 180f), FaceEyePoint(84f, 180f), FaceEyePoint(84f, 184f), FaceEyePoint(80f, 184f),
            FaceEyePoint(80f, 180f), FaceEyePoint(83f, 181f), FaceEyePoint(82f, 184f), FaceEyePoint(80f, 183f))
        val fallback = measure(data, tiny)
        assertArrayEquals(baseline.jawLeft, fallback.jawLeft, 0.0)
        assertTrue(fallback.outlineUsed)
    }
}
