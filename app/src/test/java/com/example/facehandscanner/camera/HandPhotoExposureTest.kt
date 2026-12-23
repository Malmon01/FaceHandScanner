package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class HandPhotoExposureTest {
    private fun ev(isFront: Boolean, median: Int, region: String = "landmarks") =
        HandPhotoExposure.photoEv(isFront, HandBacklightReading(0f, median, region))

    @Test fun onlyAVeryBrightFrontPalmIsDarkened() {
        assertEquals(-1f, ev(true, 170), 0f)
        assertEquals(0f, ev(true, 169), 0f)
        assertEquals(0f, ev(false, 220), 0f)
    }

    @Test fun unknownPalmChangesNothing() {
        assertEquals(0f, HandPhotoExposure.photoEv(true, null), 0f)
        assertEquals(0f, ev(true, 220, "centre"), 0f)
    }
}
