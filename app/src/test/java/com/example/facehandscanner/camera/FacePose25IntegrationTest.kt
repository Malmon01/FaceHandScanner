package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

/** Shared preview/photo boundary contract, not certification of biometric matching. */
class FacePose25IntegrationTest {
    private val complete = FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.9f,.9f)

    @Test fun perAxis25IsInclusiveAndSharedByPreviewAndPhotoRules() {
        for (yaw in listOf(-25f,0f,25f)) for (pitch in listOf(-25f,0f,25f))
            for (roll in listOf(-25f,0f,25f)) {
                val face=complete.copy(yaw=yaw,pitch=pitch,roll=roll)
                assertEquals(FaceFeatureStatus.READY,FaceCaptureRules.previewStatus(face))
                assertEquals(FaceFeatureStatus.READY,FaceCaptureRules.featureStatus(face))
            }
    }
    @Test fun justOutsideEachAxisBlocksBothPathsEvenInsidePauseMargin() {
        for (sign in listOf(-1,1)) for (face in listOf(
            complete.copy(yaw=sign*25.01f),complete.copy(pitch=sign*25.01f),
            complete.copy(roll=sign*25.01f))) {
            assertTrue(FacePoseRules.isBorderline(face.yaw,face.pitch,face.roll))
            assertEquals(FaceFeatureStatus.TURN_FORWARD,FaceCaptureRules.previewStatus(face))
            assertEquals(FaceFeatureStatus.TURN_FORWARD,FaceCaptureRules.featureStatus(face))
        }
    }
    @Test fun acceptedAngleDoesNotBypassEyesNoseMouthOrCheekChecks() {
        val face=complete.copy(yaw=25f,pitch=-25f,roll=25f)
        for (bad in listOf(face.copy(leftEyeOpen=.49f),face.copy(rightEyeOpen=null),
            face.copy(eyesAvailable=false),face.copy(noseAvailable=false),
            face.copy(mouthAvailable=false),face.copy(cheeksAvailable=false))) {
            assertNotEquals(FaceFeatureStatus.READY,FaceCaptureRules.featureStatus(bad))
        }
    }
}
