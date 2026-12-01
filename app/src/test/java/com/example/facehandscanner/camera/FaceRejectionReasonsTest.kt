package com.example.facehandscanner.camera
import org.junit.Assert.*
import org.junit.Test
class FaceRejectionReasonsTest {
 // 2026-11-13: a hat, hood or hijab passes when the face is visible; only what it hides can reject.
 @Test fun aDetectedHeadCoverAloneNeverRejects() {
  val evidence=FaceAccessoryEvidence(.9f,0f,0f)
  assertNull(FaceRejectionReasons.select(FaceAccessoryStatus.HAT,FaceEyeStatus.READY,FaceFeatureStatus.READY,
   evidence=evidence,headCoverConfirmed=true))
  assertNull(FaceRejectionReasons.select(FaceAccessoryStatus.HAT,FaceEyeStatus.READY,FaceFeatureStatus.READY))
  assertEquals("FACE_OUTLINE_COVERED",FaceRejectionReasons.select(FaceAccessoryStatus.HAT,FaceEyeStatus.READY,
   FaceFeatureStatus.READY,evidence=evidence,hair=FaceHairIssue.OUTLINE)?.code)
  assertEquals("MASK",FaceRejectionReasons.select(FaceAccessoryStatus.MASK,FaceEyeStatus.READY,FaceFeatureStatus.READY,
   evidence=FaceAccessoryEvidence(.9f,0f,.9f))?.code)
 }
 @Test fun confirmedCoverPreservesExistingEyeAndModelPriority() {
  val evidence=FaceAccessoryEvidence(.9f,0f,0f)
  for(eye in listOf(FaceEyeStatus.HAIR,FaceEyeStatus.GLARE,FaceEyeStatus.DARK))
   assertEquals("EYE_"+eye.name,FaceRejectionReasons.select(FaceAccessoryStatus.HAT,eye,FaceFeatureStatus.READY,
    evidence=evidence,headCoverConfirmed=true)?.code)
  assertEquals("MODEL_UNAVAILABLE",FaceRejectionReasons.select(FaceAccessoryStatus.UNAVAILABLE,FaceEyeStatus.READY,
   FaceFeatureStatus.READY,evidence=evidence,headCoverConfirmed=true)?.code)
 }
 @Test fun validPhotoPasses() { assertNull(FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,FaceFeatureStatus.READY)) }
 @Test fun missingEyesNeverPass() { assertEquals("EYE_UNKNOWN",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,null,FaceFeatureStatus.READY)?.code) }
 @Test fun hairWinsOverLensGuess() { assertEquals("EYE_HAIR",FaceRejectionReasons.select(FaceAccessoryStatus.SUNGLASSES,FaceEyeStatus.HAIR,FaceFeatureStatus.EYES_UNAVAILABLE)?.code) }
 @Test fun detectionFailureDoesNotClaimTooClose() { assertEquals("HEAD_UNKNOWN",FaceRejectionReasons.select(FaceAccessoryStatus.INCOMPLETE,null,FaceFeatureStatus.READY,FaceHeadIssue.DETECTION)?.code) }
 @Test fun actualCropMarginExplainsDistance() { assertEquals("HEAD_MARGIN",FaceRejectionReasons.select(FaceAccessoryStatus.INCOMPLETE,null,FaceFeatureStatus.READY,FaceHeadIssue.CROP_MARGIN)?.code) }
 @Test fun unavailableModelCannotBeRescuedByVisibleEyes() { assertEquals("MODEL_UNAVAILABLE",FaceRejectionReasons.select(FaceAccessoryStatus.UNAVAILABLE,FaceEyeStatus.READY,FaceFeatureStatus.READY)?.code) }
 @Test fun clearEyesCannotRescueSunglassesPrediction() { assertNotNull(FaceRejectionReasons.select(FaceAccessoryStatus.SUNGLASSES,FaceEyeStatus.READY,FaceFeatureStatus.READY)) }
 @Test fun glareMessageTellsHowToFix() {
  // 2026-11-24 rule B+C+D: how to fix it (tilt, turn from the window) and the option to take glasses off.
  val m=FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.GLARE,FaceFeatureStatus.EYES_UNAVAILABLE)!!.message
  for(part in listOf("แสงสะท้อน","ก้มหรือเงยหน้า","หันหลังให้หน้าต่าง","ถอดแว่น")) assertTrue(part, m.contains(part))
 }
 @Test fun uncertainLensMessageTellsHowToFix() {
  // 2026-11-24 rule B+C+D: sunglasses score between clear and present on clear glasses with a reflection.
  val r=FaceRejectionReasons.select(FaceAccessoryStatus.UNCERTAIN,FaceEyeStatus.READY,FaceFeatureStatus.READY,evidence=FaceAccessoryEvidence(0f,.6f,0f))
  assertEquals("LENS_UNCERTAIN",r?.code)
  for(part in listOf("เลนส์","ก้มหรือเงยหน้า","หันหลังให้หน้าต่าง","ถอดแว่น")) assertTrue(part, r!!.message.contains(part))
 }
 @Test fun glareWinsOverGenericClosedEye() { assertEquals("EYE_GLARE",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.GLARE,FaceFeatureStatus.EYES_UNAVAILABLE)?.code) }
 @Test fun measuredDarkEyesHaveActionableMessageBeforeUncertainHat() {
  val result=FaceRejectionReasons.select(FaceAccessoryStatus.INCOMPLETE,FaceEyeStatus.DARK,FaceFeatureStatus.EYES_UNAVAILABLE)
  assertEquals("EYE_DARK",result?.code)
  assertEquals("ดวงตามืดเกินไป หากใส่แว่นดำหรือแว่นเลนส์สี กรุณาถอดออก หรือหันหน้าเข้าหาแสง แล้วถ่ายใหม่",result?.message)
 }
 @Test fun hairAndHatAreNotRemappedToDarkness() {
  assertEquals("EYE_HAIR",FaceRejectionReasons.select(FaceAccessoryStatus.INCOMPLETE,FaceEyeStatus.HAIR,FaceFeatureStatus.READY)?.code)
  assertNull(FaceRejectionReasons.select(FaceAccessoryStatus.HAT,FaceEyeStatus.READY,FaceFeatureStatus.READY))
  assertEquals("FEATURE_EYES_UNAVAILABLE",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,FaceFeatureStatus.EYES_UNAVAILABLE)?.code)
 }
 @Test fun spatialHeadUncertaintyDoesNotAccuseHairOrDarkness() {
  assertNull(FaceRejectionReasons.select(FaceAccessoryStatus.UNCERTAIN,FaceEyeStatus.READY,FaceFeatureStatus.READY,
   FaceHeadIssue.COVER_UNCERTAIN,FaceAccessoryEvidence(.3f,.1f,.1f)))
  for(eye in listOf(FaceEyeStatus.HAIR,FaceEyeStatus.DARK,FaceEyeStatus.GLARE))
   assertEquals("EYE_"+eye.name,FaceRejectionReasons.select(FaceAccessoryStatus.UNCERTAIN,eye,FaceFeatureStatus.READY,FaceHeadIssue.COVER_UNCERTAIN)?.code)
 }
 @Test fun measuredExposureRemainsASeparateGateDuringFinalMerge() {
  val dark=FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,FaceFeatureStatus.READY,exposure=FaceEyeStatus.DARK)
  assertEquals("EYE_DARK",dark?.code)
  assertEquals("ดวงตามืดเกินไป หากใส่แว่นดำหรือแว่นเลนส์สี กรุณาถอดออก หรือหันหน้าเข้าหาแสง แล้วถ่ายใหม่",dark?.message)
  assertEquals("EYE_UNKNOWN",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,FaceFeatureStatus.READY,exposure=FaceEyeStatus.UNKNOWN)?.code)
 }
 @Test fun readyExposureDoesNotEraseFeatureOrHairRejection() {
  assertEquals("FEATURE_EYES_UNAVAILABLE",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,FaceFeatureStatus.EYES_UNAVAILABLE,exposure=FaceEyeStatus.READY)?.code)
  assertEquals("EYE_HAIR",FaceRejectionReasons.select(FaceAccessoryStatus.CLEAR,FaceEyeStatus.HAIR,FaceFeatureStatus.READY,exposure=FaceEyeStatus.READY)?.code)
 }
}
