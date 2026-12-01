package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FaceHairLidRulesTest {
    private val size = 512
    private val portrait = FacePixelRegion(0, 0, 512, 512)
    private val eyes = checkNotNull(FaceEyeRegions.create(FaceEyePoint(180f, 256f), FaceEyePoint(332f, 256f), portrait, portrait))

    @Test fun hairOnlyAboveTheLeftEyeIsMeasuredOnTheLeft() {
        // d = 152; left band x 146.6..213.4, y 225.6..251.4
        val labels = ByteArray(size * size)
        for (y in 226..250) for (x in 147..213) labels[y * size + x] = 1
        val (l, r) = checkNotNull(FaceHairLidRules.lids(labels, size, 1, portrait, eyes))
        assertEquals(1.0, l, 0.08)
        assertEquals(0.0, r, 0.0)
    }

    @Test fun hairAboveTheBrowsIsNotInTheBand() {
        val labels = ByteArray(size * size)
        for (y in 0..200) for (x in 0 until size) labels[y * size + x] = 1
        val (l, r) = checkNotNull(FaceHairLidRules.lids(labels, size, 1, portrait, eyes))
        assertEquals(0.0, l, 0.0); assertEquals(0.0, r, 0.0)
    }

    @Test fun wrongGridIsRejected() {
        assertNull(FaceHairLidRules.lids(ByteArray(10), size, 1, portrait, eyes))
    }
}
