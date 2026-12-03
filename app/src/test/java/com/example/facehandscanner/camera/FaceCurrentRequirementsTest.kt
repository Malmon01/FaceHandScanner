package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

/** Application defaults; existing 1s-injected sequence fixtures test duration-independent rules. */
class FaceCurrentRequirementsTest {
    private fun face()=FaceHoldSample(.5f,.5f,.4f,.5f,1)
    @Test fun applicationGateRequiresFullOneSecondOfSourceEvidence() {
        val gate=FaceAutoCaptureGate()
        for(at in listOf(1000L,1200L,1400L,1600L,1999L))assertFalse(gate.update(face(),true,at,at))
        assertTrue(gate.update(face(),true,2000,2000))
        assertEquals(1f,gate.progress,0f)
    }
    @Test fun slowInferenceCannotSubstituteCallbackTimeForTheTwoSecondHold() {
        val gate=FaceAutoCaptureGate()
        for(at in listOf(1000L,1250L,1500L,1749L))assertFalse(gate.update(face(),true,at,at+700))
        assertEquals(.749f,gate.progress,.001f)
        assertFalse(gate.update(face(),true,1749,2540)) // duplicated source
        assertTrue(gate.update(face(),true,2000,2700))
    }
    @Test fun defaultFlowCannotShutterUntilPostFocusOneSecondThenSavesOnce() {
        val flow=FaceCaptureFlow();flow.reset(900)
        assertEquals(FaceFlowAction.FOCUS,flow.observe(face(),true,true,1000,1000).action)
        assertTrue(flow.completeFocus(flow.token,1100))
        assertEquals("pre_focus_frame",flow.observe(face(),true,true,1050,1200).reason)
        for(at in listOf(1200L,1400L,1600L,1800L,2199L))
            assertEquals(FaceFlowAction.NONE,flow.observe(face(),true,true,at,at).action)
        assertEquals(FaceFlowAction.CAPTURE,flow.observe(face(),true,true,2200,2200).action)
        val token=flow.token
        assertEquals(FaceFlowAction.NONE,flow.observe(face(),true,true,2300,2300).action)
        assertTrue(flow.jpegReceived(token));assertTrue(flow.saving(token));assertTrue(flow.saved(token))
        assertFalse(flow.jpegReceived(token));assertEquals(FaceFlowStage.SAVED,flow.stage)
    }
    @Test fun invalidIntervalNeverCountsAndMovementRestartsDefaultHold() {
        val gate=FaceAutoCaptureGate()
        gate.update(face(),true,1000,1000);gate.update(face(),true,1500,1500)
        gate.pause(2000,2000)
        assertFalse(gate.update(face(),true,2500,2500));assertEquals(.5f,gate.progress,.001f) // 2026-12-02: 500 of 1000 ms; paused interval not counted
        assertFalse(gate.update(face().copy(centerX=.6f),true,3000,3000));assertEquals(0f,gate.progress,0f)
    }
    @Test fun staleFramesCannotAuthorizeDefaultFlow() {
        val flow=FaceCaptureFlow();flow.reset(900)
        flow.observe(face(),true,true,1000,1000);flow.completeFocus(flow.token,1100)
        for(at in 1200L..1700L step 250)flow.observe(face(),true,true,at,at)
        assertEquals(FaceFlowAction.NONE,flow.observe(face(),true,true,3200,4100).action)
        assertFalse(flow.frameEligible)
    }
    @Test fun countdownShootsAtOneSecond() {
        assertEquals(1000L,FaceAutoCaptureGate.HOLD_DURATION_MS)
        assertTrue(FaceAttentionCue.holdMessage(0f).contains("1"))
        assertTrue(FaceAttentionCue.holdMessage(.5f).contains("1"))
        assertTrue(FaceAttentionCue.holdMessage(Float.NaN).contains("1"))
        assertTrue(FaceAttentionCue.isHoldMessage(FaceAttentionCue.holdMessage(.5f)))
        assertTrue(FaceAttentionCue.countMessage(2).contains("2"))
        assertTrue(FaceAttentionCue.countMessage(3).contains("3"))
    }
    @Test fun productionPoliciesIncludeJpegHandGuardAndStrictJointEyeConfirmation() {
        assertTrue(FaceHandGuard.ENABLED);assertFalse(FaceHandGuard.LIVE_ENABLED)
        assertTrue(FaceEyeContourTrial.ENABLED)
    }
    @Test fun smallCoverEvidenceCannotBeClearedByTheOtherHeadBeingClear() {
        val counts=IntArray(19).apply {this[18]=1190;this[1]=30000;this[17]=20000;this[0]=48810}
        val spatial=FaceHatParsingRules.incidental(counts,100000)
        assertEquals(FaceAccessoryStatus.UNCERTAIN,spatial)
        assertEquals(FaceAccessoryStatus.UNCERTAIN,FaceHatParsingRules.combine(FaceAccessoryEvidence(.014f,0f,0f),spatial))
    }
    @Test fun opaqueLensRejectionAsksForRemovalAndCannotBeRescuedByVisibleEyeLabels() {
        val result=FaceRejectionReasons.select(FaceAccessoryStatus.SUNGLASSES,FaceEyeStatus.READY,FaceFeatureStatus.READY)
        assertEquals("LENS_UNCLEAR",result?.code);assertTrue(checkNotNull(result).message.contains("ถอดแว่น"))
    }
}
