package com.example.facehandscanner.camera
import android.graphics.PointF
import org.junit.Assert.*
import org.junit.Test
class HandCaptureUsabilityTest {
 private fun frame(tilt:Float?)=HandFrameResult(handCount=1,handSides=listOf(HandSide.RIGHT),handPoses=listOf(HandPose.OPEN),handFacings=listOf(HandFacing.PALM),
  handPoints=listOf(PalmCaptureFixture.points()),imageWidth=640,imageHeight=480,palmTiltDegrees=listOf(tilt))
 @Test fun trialAngleRequiresValidEstimateWithinThirtyDegrees() {
  for(tilt in listOf(0f,10f,15f,17f,20f,25f,30f)) assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assess(frame(tilt)))
  for(tilt in listOf(30.01f,35f,90f)) assertEquals(HandCaptureStatus.PALM_TILTED,HandCaptureRules.assess(frame(tilt)))
  for(tilt in listOf(null,Float.NaN,Float.POSITIVE_INFINITY,-1f,91f)) assertEquals(HandCaptureStatus.PALM_ANGLE_UNKNOWN,HandCaptureRules.assess(frame(tilt)))
 }
 @Test fun absentOrMultipleEstimatesCannotAuthorizeCapture() {
  assertEquals(HandCaptureStatus.PALM_ANGLE_UNKNOWN,HandCaptureRules.assess(frame(0f).copy(palmTiltDegrees=emptyList())))
  assertEquals(HandCaptureStatus.PALM_ANGLE_UNKNOWN,HandCaptureRules.assess(frame(0f).copy(palmTiltDegrees=listOf(0f,0f))))
 }
 @Test fun captureStartRequiresItsOwnValidAngleBeforeAcquisition() {
  for(tilt in listOf(null,Float.NaN,30.01f,35f)) {
   assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assessForCaptureStart(frame(tilt)))
   assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assess(frame(tilt)))
  }
  for(tilt in listOf(0f,10f,15f,17f,20f,25f,30f)) {
   assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assessForCaptureStart(frame(tilt)))
  }
  assertEquals(HandCaptureStatus.NOT_OPEN,HandCaptureRules.assessForCaptureStart(frame(0f).copy(handPoses=listOf(HandPose.CLOSED))))
  assertEquals(HandCaptureStatus.NOT_PALM,HandCaptureRules.assessForCaptureStart(frame(0f).copy(handFacings=listOf(HandFacing.BACK))))
  assertEquals(HandCaptureStatus.MULTIPLE_HANDS,HandCaptureRules.assessForCaptureStart(frame(0f).copy(handCount=2)))
 }
 @Test fun capturedImageMustPassItsOwnAngleDespiteGoodPreview() {
  assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assess(frame(5f)))
  assertEquals(HandCaptureStatus.PALM_TILTED,HandCaptureRules.assess(frame(31f)))
 }
 @Test fun backOfHandCannotUseDiagnosticAngleToPass() { assertEquals(HandCaptureStatus.NOT_PALM,HandCaptureRules.assess(frame(0f).copy(handFacings=listOf(HandFacing.BACK)))) }
 @Test fun fistStillRejected() { assertEquals(HandCaptureStatus.NOT_OPEN,HandCaptureRules.assess(frame(0f).copy(handPoses=listOf(HandPose.CLOSED)))) }
 @Test fun unknownSideStillRejected() { assertEquals(HandCaptureStatus.UNKNOWN_SIDE,HandCaptureRules.assess(frame(0f).copy(handSides=listOf(HandSide.UNKNOWN)))) }
 @Test fun multipleHandsStillRejected() { assertEquals(HandCaptureStatus.MULTIPLE_HANDS,HandCaptureRules.assess(frame(0f).copy(handCount=2))) }
 @Test fun oldEvidenceExpiresForBothDisplayAndShutter() { assertTrue(HandLivePolicy.isFresh(1000,1800));assertFalse(HandLivePolicy.isFresh(1000,1801)) }
 @Test fun strictPoseFailureCannotAuthorizePreviewOrActualPhoto() {
  for(pose in listOf(HandPose.UNKNOWN,HandPose.CLOSED)) {
   val bad=frame(10f).copy(handPoses=listOf(pose))
   assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assessForCaptureStart(bad))
   assertNotEquals(HandCaptureStatus.PASSED_HAND_CHECKS,HandCaptureRules.assess(bad))
  }
 }

}
