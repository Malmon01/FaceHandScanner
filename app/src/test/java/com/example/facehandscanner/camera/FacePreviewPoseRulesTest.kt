package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FacePreviewPoseRulesTest {
    // ML Kit FAST preview vs MediaPipe on the same Tecno frame (F3a 2026-11-23): pitch differed by ~7 deg.
    private val mlkit = FaceFeatureEvidence(yaw = 1f, pitch = 9f, roll = 0.5f, eyesAvailable = true, noseAvailable = true,
        mouthAvailable = true, cheeksAvailable = true, leftEyeOpen = null, rightEyeOpen = null)
    private val pose = FaceMeshPose(yaw = 0.2f, pitch = 2.3f, roll = 0.1f)

    @Test fun freshMediaPipePoseReplacesMlkitAngles() {
        val (e, src) = FacePreviewPoseRules.choose(mlkit, FaceMeshPreviewSnapshot(1000, 1, pose, false), 1200, false)
        assertEquals("mediapipe", src); assertEquals(2.3f, e!!.pitch, 0f); assertEquals(0.2f, e.yaw, 0f); assertEquals(0.1f, e.roll, 0f)
        assertEquals(mlkit.eyesAvailable, e.eyesAvailable)
    }

    @Test fun staleOrMissingMediaPipeMeansWait() {
        assertNull(FacePreviewPoseRules.choose(mlkit, FaceMeshPreviewSnapshot(1000, 1, pose, false), 1251, false).first)
        assertEquals("mediapipe_pending", FacePreviewPoseRules.choose(mlkit, null, 1000, false).second)
        val two = FacePreviewPoseRules.choose(mlkit, FaceMeshPreviewSnapshot(1000, 2, null, false), 1100, false)
        assertNull(two.first); assertEquals("mediapipe_faces_2", two.second)
    }

    @Test fun mlkitIsUsedOnlyWhenMediaPipeCannotRun() {
        assertEquals(mlkit, FacePreviewPoseRules.choose(mlkit, null, 1000, true).first)
        assertEquals("mlkit_fallback_error", FacePreviewPoseRules.choose(mlkit, FaceMeshPreviewSnapshot(1000, 0, null, true), 1100, false).second)
    }

    @Test fun noMlkitFaceStaysNoFace() {
        assertEquals(null to "no_face", FacePreviewPoseRules.choose(null, FaceMeshPreviewSnapshot(1000, 1, pose, false), 1100, false))
    }
}
