package com.example.facehandscanner.camera
import org.junit.Test
import org.junit.Assert.*
class FaceEyeReadinessRulesTest {
 @Test fun recordedGlassesFallbackCannotBypassMissingDirectDetail() {
  val reasons=mutableListOf<String>()
  assertFalse(FaceEyeReadinessRules.confirms(true,.07497877f,.3251862f,true,true,FaceEyeStatus.READY,
   FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,false,.9380698f,.9991678f) { reasons+=it })
  assertEquals(listOf("direct_parser_eye_detail_missing"),reasons)
 }
 @Test fun recordedClosedEyeEvidenceRemainsBlockedAndRecordedBareFaceScoresStayReady() {
  assertFalse(FaceEyeReadinessRules.confirms(true,.0073008537f,.0026093721f,true,true,FaceEyeStatus.READY,
   FaceAccessoryStatus.CLEAR,FaceEyeStatus.READY,true,.017141318f,.0023804293f))
  val e=FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.99285287f,.9939524f)
  assertEquals(FaceFeatureStatus.READY,FaceCaptureRules.featureStatus(e))
 }
 private fun confirm(enabled:Boolean=true,left:Float?=.48699647f,right:Float?=.9952638f,
  landmarks:Boolean=true,geometry:Boolean=true,exposure:FaceEyeStatus=FaceEyeStatus.READY,
  accessory:FaceAccessoryStatus=FaceAccessoryStatus.CLEAR,parser:FaceEyeStatus?=FaceEyeStatus.READY,
  direct:Boolean=true,a:Float?=.9957217f,b:Float?=.99995196f)=FaceEyeReadinessRules.confirms(enabled,left,right,landmarks,geometry,exposure,accessory,parser,direct,a,b)
 @Test fun observedOpenAndClosedEyeEvidenceStayDistinct() {
  assertTrue(confirm())
  assertFalse(confirm(left=.0073008537f,right=.0026093721f,parser=FaceEyeStatus.UNCLEAR,direct=false,a=.017141318f,b=.0023804293f))
 }
 @Test fun parserReadyOrGlassesFallbackAloneCannotConfirm() {
  assertFalse(confirm(a=null,b=null));assertFalse(confirm(direct=false))
  assertFalse(confirm(a=.49f));assertFalse(confirm(b=.49f))
 }
 @Test fun exposureHairAccessoryAndGeometryRemainRequired() {
  for(s in FaceEyeStatus.entries.filter { it!=FaceEyeStatus.READY }) assertFalse(confirm(exposure=s))
  for(s in FaceEyeStatus.entries.filter { it!=FaceEyeStatus.READY }) assertFalse(confirm(parser=s))
  for(s in FaceAccessoryStatus.entries.filter { it!=FaceAccessoryStatus.CLEAR }) assertFalse(confirm(accessory=s))
  assertFalse(confirm(landmarks=false));assertFalse(confirm(geometry=false))
 }
 @Test fun missingNonfiniteAndOutOfRangeScoresCannotConfirm() {
  for(v in listOf(null,Float.NaN,Float.POSITIVE_INFINITY,-.01f,1.01f)) {
   assertFalse(confirm(left=v));assertFalse(confirm(right=v));assertFalse(confirm(a=v));assertFalse(confirm(b=v))
  }
 }
 @Test fun disabledTrialPreservesBaselineLowMlkitRejection() {
  assertFalse(confirm(enabled=false))
  val e=FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.48699647f,.9952638f)
  assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE,FaceCaptureRules.featureStatus(e,confirm(enabled=false)))
 }
 @Test fun confirmedOpennessCannotHideMissingOtherFeaturesOrInvalidMlkitData() {
  val e=FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.48699647f,.9952638f)
  assertEquals(FaceFeatureStatus.READY,FaceCaptureRules.featureStatus(e,confirm()))
  assertEquals(FaceFeatureStatus.LOWER_FACE_UNAVAILABLE,FaceCaptureRules.featureStatus(e.copy(noseAvailable=false),true))
  assertEquals(FaceFeatureStatus.FACE_UNAVAILABLE,FaceCaptureRules.featureStatus(e.copy(cheeksAvailable=false),true))
  assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE,FaceCaptureRules.featureStatus(e.copy(leftEyeOpen=null),true))
 }
}
