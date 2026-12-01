package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceShutterRulesTest {
    private val pose = FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.9f,.9f)
    private val sample = FaceHoldSample(.5f,.5f,.4f,.5f,1)
    private fun frame(at: Long = 2200, id: Long = 4, e: FaceFeatureEvidence? = pose) = FaceShutterFrame(id,at,e,true,true)
    private fun ready(): FaceCaptureFlow {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        assertEquals(FaceFlowAction.FOCUS,f.observe(sample,true,true,1000,1000).action)
        assertTrue(f.completeFocus(f.token,1100))
        f.observe(sample,true,true,1200,1200); f.observe(sample,true,true,1700,1700)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2200,2200).action)
        return f
    }
    @Test fun inclusive25AndOutsideBothDirectionsEveryAxis() {
        for (axis in 0..2) for (sign in listOf(-1,1)) {
            fun evidence(value: Float) = when(axis) { 0 -> pose.copy(yaw=value);1 -> pose.copy(pitch=value);else -> pose.copy(roll=value) }
            val limit=frame(e=evidence(sign*25f))
            assertTrue(FaceShutterRules.assess(limit,4,2200).allowed)
            val bad=FaceShutterRules.assess(frame(e=evidence(sign*25.01f)),4,2200)
            assertFalse(bad.allowed); assertTrue(bad.reason.startsWith("pose_"))
        }
    }
    @Test fun readyThenOutOfAngleAtShutterRevokesAndReturnsToAlignment() {
        for (e in listOf(pose.copy(yaw=30f),pose.copy(pitch=30f),pose.copy(roll=-30f))) {
            val f=ready(); val token=f.token
            assertFalse(f.authorizeShutter(token,frame(e=e),4,2200).allowed)
            assertEquals(FaceFlowStage.ALIGN,f.stage);assertFalse(f.frameEligible)
            assertFalse(f.jpegReceived(token));assertFalse(f.completeFocus(token,2201))
        }
    }
    @Test fun newerAnalyzerResultWaitingOnMainCannotReuseOldGoodFrame() {
        val f=ready()
        assertEquals("newer_analysis_pending",f.authorizeShutter(f.token,frame(),5,2200).reason)
        assertEquals(FaceFlowStage.ALIGN,f.stage)
    }
    @Test fun staleFutureMissingAndInvalidPoseNeverAuthorize() {
        for (bad in listOf(frame(at=1399),frame(at=2201),frame(e=null),frame(id=0),
            frame(e=pose.copy(yaw=Float.NaN)),frame(e=pose.copy(pitch=Float.POSITIVE_INFINITY)),
            frame(e=pose.copy(roll=Float.NEGATIVE_INFINITY)))) {
            val f=ready();assertFalse(f.authorizeShutter(f.token,bad,bad.sequence,2200).allowed)
            assertEquals(FaceFlowStage.ALIGN,f.stage)
        }
        assertFalse(FaceShutterRules.assess(null,null,2200).allowed)
        assertTrue(FaceShutterRules.assess(frame(at=1400),4,2200).allowed)
    }
    @Test fun oldRequestCannotAuthorizeOrResetNewerSession() {
        val f=ready();val old=f.token;f.reset(3000)
        val current=f.token
        assertEquals("old_request",f.authorizeShutter(old,frame(),4,3100).reason)
        assertEquals(current,f.token);assertEquals(FaceFlowStage.ALIGN,f.stage)
        assertFalse(f.completeFocus(old,3100))
    }
    @Test fun reenterBoundsAfterBlockedShutterCanCompleteNormallyOnce() {
        val f=ready();val old=f.token
        assertFalse(f.authorizeShutter(old,frame(e=pose.copy(pitch=30f)),4,2200).allowed)
        assertEquals(FaceFlowAction.FOCUS,f.observe(sample,true,true,2300,2300).action)
        assertTrue(f.completeFocus(f.token,2400))
        f.observe(sample,true,true,2500,2500);f.observe(sample,true,true,3000,3000)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,3500,3500).action)
        val token=f.token
        assertFalse(f.authorizeShutter(old,frame(3500,8),8,3500).allowed)
        assertTrue(f.authorizeShutter(token,frame(3500,8),8,3500).allowed)
        assertTrue(f.jpegReceived(token));assertFalse(f.jpegReceived(token))
    }
    @Test fun historicalPauseAndLateFocusCallbackCannotShowReadyForBadPose() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900);f.observe(sample,true,true,1000,1000)
        val token=f.token
        f.observe(sample,false,true,1050,1050,canPause=true)
        assertTrue(f.completeFocus(token,1100))
        assertFalse(FaceAttentionCue.preparing(f,false))
        assertFalse(FaceAttentionCue.preparing(f,true)) // historical qualification is insufficient
        val invalid=frame(1200,3,pose.copy(pitch=26f))
        f.observe(sample,false,true,1200,1200,canPause=true)
        assertFalse(FaceAttentionCue.preparing(f,FaceShutterRules.assess(invalid,3,1200).allowed))
        assertFalse(f.frameEligible)
    }
    @Test fun qualityFailuresStillBlockWhenAnglesAreGood() {
        for (bad in listOf(frame().copy(positioned=false),frame().copy(sharp=false)))
            assertFalse(FaceShutterRules.assess(bad,4,2200).allowed)
    }
}
