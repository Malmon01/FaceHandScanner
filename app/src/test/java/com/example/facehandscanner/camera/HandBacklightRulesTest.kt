package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandBacklightRulesTest {
    private fun synthetic(palmLuma: Int, whitePercent: Int): HandBacklightReading {
        return measureLuma(
            luma = { x, y ->
                if (x < whitePercent * 64 / 100 && y < 32) 255
                else if (x in 20..43 && y in 20..43) palmLuma
                else 120
            },
            width = 64,
            height = 64,
            palmLeft = 20,
            palmTop = 20,
            palmRight = 43,
            palmBottom = 43,
            region = "landmarks"
        )!!
    }

    @Test fun brightFrameAndDarkPalmIsBacklit() {
        assertTrue(HandBacklightRules.isBacklit(synthetic(70, 10)))
    }

    @Test fun noClippedPixelsIsNotBacklit() {
        assertFalse(HandBacklightRules.isBacklit(synthetic(70, 0)))
    }

    @Test fun brightPalmIsNotBacklit() {
        assertFalse(HandBacklightRules.isBacklit(synthetic(110, 10)))
    }

    @Test fun palmAt100IsBacklitWithNewThreshold() {
        assertTrue(HandBacklightRules.isBacklit(synthetic(100, 10)))
    }

    @Test fun rejectsPassedOnlyWhenReadingIsBacklit() {
        assertTrue(HandBacklightRules.rejectsPassed(synthetic(100, 10)))
        assertFalse(HandBacklightRules.rejectsPassed(synthetic(100, 0)))
        assertFalse(HandBacklightRules.rejectsPassed(synthetic(110, 10)))
        assertFalse(HandBacklightRules.rejectsPassed(null))
    }

    @Test fun hintIsReturnedForBacklitFailureStatuses() {
        val reading = synthetic(100, 10)
        listOf(
            HandCaptureStatus.NOT_PALM,
            HandCaptureStatus.UNKNOWN_SIDE,
            HandCaptureStatus.PALM_TOO_DARK,
            HandCaptureStatus.QUALITY_UNCERTAIN,
            HandCaptureStatus.IMAGE_UNCLEAR
        ).forEach { status ->
            assertEquals(HandBacklightRules.HINT, HandBacklightRules.hintFor(status, reading))
        }
    }

    @Test fun poseFailureDoesNotGetBacklightHint() {
        assertEquals(null, HandBacklightRules.hintFor(HandCaptureStatus.PALM_TILTED, synthetic(100, 10)))
    }

    @Test fun hintRequiresBacklitReading() {
        assertEquals(null, HandBacklightRules.hintFor(HandCaptureStatus.NOT_PALM, synthetic(100, 0)))
        assertEquals(null, HandBacklightRules.hintFor(HandCaptureStatus.NOT_PALM, null))
    }

    @Test fun choosesLandmarkAndCentreRegions() {
        val landmarks = HandBacklightRules.palmBounds(100, 100, listOf(10f to 10f, 20f to 30f, 30f to 40f, 40f to 50f, 50f to 60f))
        val centre = HandBacklightRules.palmBounds(100, 100, null)
        assertEquals("landmarks", landmarks.region)
        assertEquals("centre", centre.region)
    }
}
