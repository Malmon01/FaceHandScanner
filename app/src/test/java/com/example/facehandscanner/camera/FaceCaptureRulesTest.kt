package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceCaptureRulesTest {
    private fun ready() = FaceFeatureEvidence(0f, 0f, 0f, true, true, true, true, 0.9f, 0.9f)
    private fun face(id: Int? = 1, x: Float = 0.5f, w: Float = 0.4f) =
        FaceHoldSample(x, 0.5f, w, 0.5f, id)

    @Test fun unavailableEvidenceCannotAuthorizeCapture() {
        assertEquals(FaceFeatureStatus.UNKNOWN, FaceCaptureRules.featureStatus(null))
        assertEquals(FaceFeatureStatus.UNKNOWN, FaceCaptureRules.featureStatus(ready().copy(yaw = Float.NaN)))
    }
    @Test fun missingMouthOrNoseWithdrawsPermission() {
        assertEquals(FaceFeatureStatus.LOWER_FACE_UNAVAILABLE,
            FaceCaptureRules.featureStatus(ready().copy(mouthAvailable = false)))
        assertEquals(FaceFeatureStatus.LOWER_FACE_UNAVAILABLE,
            FaceCaptureRules.featureStatus(ready().copy(noseAvailable = false)))
    }
    @Test fun closedEyesOrUnavailableProbabilityCannotPass() {
        assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE,
            FaceCaptureRules.featureStatus(ready().copy(leftEyeOpen = 0.1f)))
        assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE,
            FaceCaptureRules.featureStatus(ready().copy(rightEyeOpen = null)))
    }
    @Test fun turnedHeadMustReturnForward() {
        assertEquals(FaceFeatureStatus.TURN_FORWARD,
            FaceCaptureRules.featureStatus(ready().copy(yaw = 26f)))
        assertEquals(FaceFeatureStatus.TURN_FORWARD,
            FaceCaptureRules.featureStatus(ready().copy(roll = -26f)))
    }
    @Test fun completeEvidencePassesFeatureGuardOnly() {
        // Deliberately does not assert "no mask", "no sunglasses", "live" or "same person".
        assertEquals(FaceFeatureStatus.READY, FaceCaptureRules.featureStatus(ready()))
    }
    @Test fun staleAndFutureFramesNeverAuthorizeCapture() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        assertFalse(gate.update(face(), true, 1000, 2000))
        assertFalse(gate.update(face(), true, 3000, 2000))
        assertFalse(gate.update(face(), true, 0, 2000))
    }
    @Test fun stableDistinctSamplesNeedOneSecond() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        assertFalse(gate.update(face(), true, 1000, 1000))
        assertFalse(gate.update(face(), true, 1500, 1500))
        assertTrue(gate.update(face(), true, 2000, 2000))
    }
    @Test fun duplicateFramesDoNotAdvanceHold() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        gate.update(face(), true, 1000, 1000)
        assertFalse(gate.update(face(), true, 1000, 1500))
        assertFalse(gate.update(face(), true, 1500, 1500))
    }
    @Test fun wrongPoseResetsAccumulatedHold() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        gate.update(face(), true, 1000, 1000)
        gate.update(face(), true, 1500, 1500)
        assertFalse(gate.update(face(), false, 1800, 1800))
        assertFalse(gate.update(face(), true, 2000, 2000))
    }
    @Test fun movementAndPersonChangeStartNewHold() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        gate.update(face(), true, 1000, 1000)
        gate.update(face(), true, 1500, 1500)
        assertFalse(gate.update(face(x = 0.6f), true, 2000, 2000))
        assertFalse(gate.update(face(id = 2, x = 0.6f), true, 2500, 2500))
    }
    @Test fun longGapAndLifecycleResetNeedNewHold() {
        val gate = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        gate.update(face(), true, 1000, 1000)
        gate.update(face(), true, 1500, 1500)
        assertFalse(gate.update(face(), true, 2500, 2500))
        gate.reset()
        assertFalse(gate.update(face(), true, 3000, 3000))
    }
}
