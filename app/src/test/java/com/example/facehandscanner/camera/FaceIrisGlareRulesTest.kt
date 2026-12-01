package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Values from build/blaze-study-20261123/replayOff.json (mediapipe_eye_study), labels from build/d3-20261123. */
class FaceIrisGlareRulesTest {
    private fun m(sclera: Float, p90: Int) = FaceIrisMeasure(15f, 50f, sclera, sclera - 50f, 20f, 30, p90, 400, 300)

    @Test fun streakAcrossOneIrisWouldReject() {
        // glasses_n6 (user: fail): L sclera 68.0 p90 138, R sclera 68.5 p90 61.
        assertTrue(FaceIrisGlareRules.wouldReject(m(68.0f, 138), m(68.5f, 61)))
        // liveD1_183739 photo C (user: fail): L 82.5 / 155, R 71.2 / 73.
        assertTrue(FaceIrisGlareRules.wouldReject(m(82.5f, 155), m(71.2f, 73)))
    }

    @Test fun passingPhotosDoNot() {
        // liveD1_183631 clear glasses (pass): L 62.0 / 81, R 73.1 / 60.
        assertFalse(FaceIrisGlareRules.wouldReject(m(62.0f, 81), m(73.1f, 60)))
        // beard_pexels_11800909 (saved, correct): both eyes high, 83 / 54.
        assertFalse(FaceIrisGlareRules.wouldReject(m(40f, 123), m(40f, 94)))
    }

    @Test fun missingEyeIsNoDecision() {
        assertFalse(FaceIrisGlareRules.wouldReject(m(68f, 138), null))
        assertNull(FaceIrisGlareRules.glare(null))
        assertEquals(70f, FaceIrisGlareRules.glare(m(68f, 138))!!, 1e-3f)
    }
}
