package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceLensReflectionStudyTest {
    // Eye 100 px wide: corners (100,200)-(200,200), brow line y = 160 -> box x 75..225, y 160..290 (151 x 131).
    private val a = FaceEyePoint(100f, 200f); private val b = FaceEyePoint(200f, 200f)
    private val brow = listOf(FaceEyePoint(120f, 160f), FaceEyePoint(180f, 160f))
    private val c = FaceEyePoint(150f, 200f)

    @Test fun thinFrameLineIsRemoved() {
        // Skin 120 with a 3 px bright frame line (k = 6 px) across the box.
        val m = checkNotNull(FaceLensReflectionStudy.measure({ _, y -> if (y in 250..252) 230 else 120 }, 400, 400, a, b, brow, c))
        assertEquals(151, m.boxW); assertEquals(131, m.boxH); assertEquals(6, m.k)
        assertTrue(m.brightPct > 1f); assertEquals(0f, m.openPct, 1e-6f); assertEquals(0f, m.blobPct, 1e-6f)
    }

    @Test fun filledReflectionPatchRemains() {
        // A 30 x 20 window reflection (190) on skin 120.
        val m = checkNotNull(FaceLensReflectionStudy.measure({ x, y -> if (x in 110..139 && y in 170..189) 190 else 120 }, 400, 400, a, b, brow, c))
        val expected = 100f * 600 / (151 * 131)
        assertEquals(expected, m.blobPct, 1e-3f); assertEquals(expected, m.openPct, 1e-3f)
    }

    @Test fun eyeBandSeesReflectionOverTheLidButNotAboveTheEye() {
        // Eye width 100, centre y 200: band y 155..230. Box y 160..290 (131 rows), band rows 0..70 (71 rows).
        val overLid = checkNotNull(FaceLensReflectionStudy.measure({ x, y -> if (x in 110..139 && y in 170..189) 190 else 120 }, 400, 400, a, b, brow, c))
        assertEquals(100f * 600 / (151 * 71), overLid.bandBlob, 1e-3f)
        assertTrue(overLid.bandNoEye > 0f)
        // Same patch lower on the lens (y 250..269), below the band: whole-lens blob only.
        val below = checkNotNull(FaceLensReflectionStudy.measure({ x, y -> if (x in 110..139 && y in 250..269) 190 else 120 }, 400, 400, a, b, brow, c))
        assertTrue(below.blobPct > 2f); assertEquals(0f, below.bandBlob, 1e-6f); assertEquals(0f, below.bandNoEye, 1e-6f)
    }

    @Test fun largestBlobPicksBiggestPatch() {
        val w = 10; val mask = BooleanArray(100)
        for (i in listOf(0, 1, 10, 11)) mask[i] = true      // 4 px
        for (i in listOf(55, 56, 57)) mask[i] = true         // 3 px
        assertEquals(4, FaceLensReflectionStudy.largestBlob(mask, w, 10))
    }

    @Test fun tinyEyeIsNoMeasure() {
        assertNull(FaceLensReflectionStudy.measure({ _, _ -> 100 }, 400, 400, a, FaceEyePoint(104f, 200f), brow, c))
    }
}
