package com.example.facehandscanner.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandFaceInPhotoRulesTest {
    @Test fun rejectsAnyDetectedFace() {
        assertFalse(HandFaceInPhotoRules.rejects(0))
        assertTrue(HandFaceInPhotoRules.rejects(1))
        assertTrue(HandFaceInPhotoRules.rejects(3))
    }

    @Test fun faceInPhotoUsesHandBesideFaceHelp() {
        val message = HandCaptureStatus.FACE_IN_PHOTO.message
        assertTrue(message.contains("\u0e02\u0e49\u0e32\u0e07\u0e43\u0e1a\u0e2b\u0e19\u0e49\u0e32"))
        assertEquals(
            HandCaptureHelp.forReason("\u0e02\u0e49\u0e32\u0e07\u0e43\u0e1a\u0e2b\u0e19\u0e49\u0e32"),
            HandCaptureHelp.forReason(message)
        )
    }
}
