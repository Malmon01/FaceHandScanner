package com.example.facehandscanner.camera
import org.junit.Assert.*
import org.junit.Test
class FaceUncertainReasonTest {
 private fun code(e:FaceAccessoryEvidence)=FaceRejectionReasons.select(FaceAccessoryStatus.UNCERTAIN,FaceEyeStatus.READY,FaceFeatureStatus.READY,evidence=e)?.code
 @Test fun lensUncertaintyIsNotCalledSunglasses() { assertEquals("LENS_UNCERTAIN",code(FaceAccessoryEvidence(.1f,.55f,.1f))) }
 // 2026-11-13: an uncertain head cover alone passes; nose/mouth/outline visibility decides instead.
 @Test fun headUncertaintyAloneDoesNotReject() { assertNull(code(FaceAccessoryEvidence(.55f,.1f,.1f))) }
 @Test fun lowerFaceUncertaintyIsSpecific() { assertEquals("LOWER_FACE_UNCERTAIN",code(FaceAccessoryEvidence(.1f,.1f,.55f))) }
 @Test fun inconsistentClearScoresCannotAuthorizePhoto() { assertEquals("ACCESSORY_DISAGREEMENT",code(FaceAccessoryEvidence(.1f,.1f,.1f))) }
}
