package com.example.facehandscanner.camera

import com.example.facehandscanner.camera.FaceMeshEyeOpenRules.Status
import org.junit.Assert.assertEquals
import org.junit.Test

/** Real Tecno blink scores from 2026-11-20 (build/mediapipe-face-20261120), with the user's pass/fail labels. */
class FaceMeshEyeOpenRulesTest {
    @Test fun openEyesPass() {
        assertEquals(Status.OPEN, FaceMeshEyeOpenRules.assess(.187f, .126f))   // live open
        assertEquals(Status.OPEN, FaceMeshEyeOpenRules.assess(.175f, .121f))   // live clear glasses
        assertEquals(Status.OPEN, FaceMeshEyeOpenRules.assess(.223f, .385f))   // live looking down slightly, highest open
        assertEquals(Status.OPEN, FaceMeshEyeOpenRules.assess(.329f, .252f))   // replay beard_20596252
    }

    @Test fun userFailsAreNotOpen() {
        assertEquals(Status.NOT_OPEN, FaceMeshEyeOpenRules.assess(.656f, .628f)) // closed
        assertEquals(Status.NOT_OPEN, FaceMeshEyeOpenRules.assess(.792f, .716f)) // closed
        assertEquals(Status.NOT_OPEN, FaceMeshEyeOpenRules.assess(.248f, .510f)) // half-open
        assertEquals(Status.NOT_OPEN, FaceMeshEyeOpenRules.assess(.358f, .404f)) // smile squint A
        assertEquals(Status.NOT_OPEN, FaceMeshEyeOpenRules.assess(.472f, .492f)) // smile squint B
    }

    @Test fun oneClosedEyeIsNotOpen() {
        assertEquals(Status.NOT_OPEN, FaceMeshEyeOpenRules.assess(.05f, .60f))
        assertEquals(Status.OPEN, FaceMeshEyeOpenRules.assess(.05f, .50f))
    }

    @Test fun missingOrBadScoresAreUnknown() {
        assertEquals(Status.UNKNOWN, FaceMeshEyeOpenRules.assess(null, .1f))
        assertEquals(Status.UNKNOWN, FaceMeshEyeOpenRules.assess(Float.NaN, .1f))
        assertEquals(Status.UNKNOWN, FaceMeshEyeOpenRules.assess(1.2f, .1f))
    }
}
