package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

internal class FaceGlassesEyeCheckTest {
    @Test fun wearsGlassesUsesPresentThresholdAndRejectsInvalidScores() {
        assertFalse(FaceGlassesEyeCheck.wearsGlasses(null))
        assertFalse(FaceGlassesEyeCheck.wearsGlasses(Float.NaN))
        assertFalse(FaceGlassesEyeCheck.wearsGlasses(.64f))
        assertTrue(FaceGlassesEyeCheck.wearsGlasses(.65f))
        assertTrue(FaceGlassesEyeCheck.wearsGlasses(.99f))
    }

    @Test fun stripRegionUsesEyeDistanceForMargins() {
        assertEquals(FacePixelRegion(200, 410, 800, 570), FaceGlassesEyeCheck.stripRegion(
            FaceEyePoint(400f, 500f), FaceEyePoint(600f, 500f), 1200, 1600))
    }

    @Test fun stripRegionClampsToImageEdges() {
        assertEquals(FacePixelRegion(0, 0, 300, 110), FaceGlassesEyeCheck.stripRegion(
            FaceEyePoint(50f, 40f), FaceEyePoint(250f, 40f), 300, 300))
    }

    @Test fun stripRegionRejectsInvalidOrTooSmallInputs() {
        assertNull(FaceGlassesEyeCheck.stripRegion(FaceEyePoint(Float.NaN, 10f), FaceEyePoint(20f, 10f), 300, 300))
        assertNull(FaceGlassesEyeCheck.stripRegion(FaceEyePoint(10f, 10f), FaceEyePoint(15f, 10f), 300, 300))
        assertNull(FaceGlassesEyeCheck.stripRegion(FaceEyePoint(5f, 10f), FaceEyePoint(15f, 10f), 20, 20))
    }

    @Test fun swappedEyeOrderGivesSameRegion() {
        val first = FaceEyePoint(400f, 500f)
        val second = FaceEyePoint(600f, 500f)
        assertEquals(FaceGlassesEyeCheck.stripRegion(first, second, 1200, 1600),
            FaceGlassesEyeCheck.stripRegion(second, first, 1200, 1600))
    }
}
