package com.example.facehandscanner.camera
import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test
class HandPalmAngleRulesTest {
 private fun cosine(d:Double)=cos(Math.toRadians(d)).toFloat()
 @Test fun frontalNormalIsZero() { assertEquals(0f,HandPalmAngleRules.fromNormalCosine(1f)!!,0.0001f) }
 @Test fun mirrorOrSideSignDoesNotChangeTilt() { assertEquals(HandPalmAngleRules.fromNormalCosine(cosine(8.0)),HandPalmAngleRules.fromNormalCosine(-cosine(8.0))) }
 @Test fun combinedTiltCannotPassAsTwoSeparateAllowedAxes() { assertFalse(HandPalmAngleRules.ready(HandPalmAngleRules.fromNormalCosine(cosine(30.0)*cosine(30.0)))) }
 @Test fun boundaryToleratesFloatRoundingOnly() {
  assertTrue(HandPalmAngleRules.ready(HandPalmAngleRules.fromNormalCosine(cosine(30.0))))
  assertFalse(HandPalmAngleRules.ready(HandPalmAngleRules.fromNormalCosine(cosine(30.01))))
 }
 @Test fun edgeOnPalmIsRejected() { assertFalse(HandPalmAngleRules.ready(HandPalmAngleRules.fromNormalCosine(0f))) }
 @Test fun unknownCannotPass() { for(v in listOf(null,Float.NaN,Float.POSITIVE_INFINITY,2f,-2f)) assertNull(HandPalmAngleRules.fromNormalCosine(v)) }
 @Test fun invalidAnglesCannotPass() { for(v in listOf(null,-1f,Float.NaN,Float.POSITIVE_INFINITY,90f)) assertFalse(HandPalmAngleRules.ready(v)) }

    @org.junit.Test fun fileRecheckToleranceOnlyWhenAsked() {
        org.junit.Assert.assertEquals(HandCaptureStatus.PALM_TILTED, HandPalmAngleRules.assess(31.3f))
        org.junit.Assert.assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS,
            HandPalmAngleRules.assess(31.3f, HandPalmAngleRules.FILE_RECHECK_TOLERANCE_DEGREES))
        org.junit.Assert.assertEquals(HandCaptureStatus.PALM_TILTED,
            HandPalmAngleRules.assess(33.5f, HandPalmAngleRules.FILE_RECHECK_TOLERANCE_DEGREES))
        org.junit.Assert.assertEquals(HandCaptureStatus.PASSED_HAND_CHECKS, HandPalmAngleRules.assess(30f))
    }
}
