package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class CaptureLightingRegressionTest {
    @Test fun cameraYUsesTheExistingRgbRangeConversion() {
        assertEquals(0, FaceLightMeter.fullRangeLuma(16))
        assertEquals(255, FaceLightMeter.fullRangeLuma(235))
        assertEquals(255, FaceLightMeter.fullRangeLuma(255))
    }
    private fun lighting(mean: Double, median: Double, dark: Double, bright: Double) =
        HandLightingRules.assess(mean, median, dark, bright, 230.0, 0.50)
    @Test fun palmDarkBrightAndUnknownCannotPass() {
        assertEquals(HandCaptureStatus.PALM_TOO_DARK, lighting(64.0,70.0,0.1,0.0))
        assertEquals(HandCaptureStatus.PALM_TOO_DARK, lighting(90.0,59.0,0.1,0.0))
        assertEquals(HandCaptureStatus.PALM_TOO_DARK, lighting(90.0,70.0,0.45,0.0))
        assertEquals(HandCaptureStatus.PALM_TOO_BRIGHT, lighting(230.0,240.0,0.0,0.50))
        assertEquals(HandCaptureStatus.PALM_LIGHT_UNKNOWN, lighting(Double.NaN,70.0,0.1,0.0))
        assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS, lighting(120.0,110.0,0.1,0.0))
    }
}
