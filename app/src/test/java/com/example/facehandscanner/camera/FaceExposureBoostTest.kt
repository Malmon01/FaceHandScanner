package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceExposureBoostTest {
    @Test fun boostsWhiteWallMeasurementsAndInclusiveBoundaries() {
        assertBoost(102.8f, 153.5f)
        assertBoost(116f, 162f)
        assertBoost(100f, 135f)
        assertBoost(125f, 170f)
    }

    @Test fun doesNotBoostMissingOrInvalidMeasurements() {
        assertEquals(0f, FaceExposureBoost.boostEv(null), 0f)
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(100f, null)), 0f)
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(0f, 150f)), 0f)
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(Float.NaN, 150f)), 0f)
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(100f, Float.NaN)), 0f)
    }

    @Test fun doesNotBoostBrightOrInsufficientlyContrastedMeasurements() {
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(126f, 200f)), 0f)
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(100f, 134f)), 0f)
        assertEquals(0f, FaceExposureBoost.boostEv(measurement(140f, 120f)), 0f)
    }

    private fun assertBoost(mean: Float, background: Float) {
        assertEquals(FaceExposureBoost.BOOST_EV, FaceExposureBoost.boostEv(measurement(mean, background)), 0f)
    }

    private fun measurement(mean: Float, background: Float?) =
        FaceLightMeasurement(meanBrightness = mean, overexposedRatio = 0f, backgroundMean = background)
}
