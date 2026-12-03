package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceGreenHoldTest {
    private val sample = FaceHoldSample(.5f,.5f,.4f,.5f,1)
    private fun holding(): FaceCaptureFlow = FaceCaptureFlow().also {
        it.reset(900)
        it.observe(sample,true,true,1000,1000)
        it.completeFocus(it.token,1100)
        it.observe(sample,true,true,1200,1200)
    }

    @Test fun greenRemainsThroughOneSecondHoldAndCameraAcquisition() {
        val f=holding()
        assertTrue(FaceGuideState.from(f,true).greenFrame)
        for(t in listOf(1400L,1600L,1800L,2199L)) {
            assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,t,t).action)
            assertTrue(FaceGuideState.from(f,true).greenFrame)
        }
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2200,2200).action)
        val feedback=FaceGuideState.from(f,false) // preview may be paused while CameraX acquires JPEG
        assertTrue(feedback.greenFrame)
        assertFalse(feedback.frameEligible)
        assertEquals(FaceGuidePhase.CAPTURE,feedback.phase)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2300,2300).action)
        assertTrue(f.jpegReceived(f.token))
        assertTrue(FaceGuideState.from(f,false).greenFrame)
    }

    @Test fun briefPauseKeepsGreenWithoutCountingInvalidTimeOrAllowingCapture() {
        val f=holding()
        f.observe(sample,true,true,1700,1700)
        val progress=f.progress
        assertEquals(FaceFlowAction.NONE,f.observe(null,false,false,1800,1800,canPause=true).action)
        val paused=FaceGuideState.from(f,false)
        assertTrue(paused.greenFrame)
        assertFalse(paused.frameEligible)
        assertEquals(progress,paused.progress,0f)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2000,2000).action)
        assertEquals(progress,f.progress,0f)
        for(t in listOf(2200L,2400L,2499L)) assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,t,t).action) // 2026-12-02: 500 ms counted before the pause
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2500,2500).action)
    }

    @Test fun realFailureAndExpiredPauseClearGreen() {
        val blocked=holding()
        blocked.observe(sample,true,true,1700,1700)
        blocked.observe(null,false,false,1800,1800)
        assertFalse(FaceGuideState.from(blocked,false).greenFrame)
        val expired=holding()
        expired.observe(sample,true,true,1700,1700)
        expired.observe(null,false,false,1800,1800,canPause=true)
        assertTrue(FaceGuideState.from(expired,false).greenFrame)
        expired.expire(2601)
        assertFalse(FaceGuideState.from(expired,false).greenFrame)
        assertFalse(expired.frameEligible)
    }

    @Test fun failedFinalAuthorizationReturnsToWhite() {
        val f=holding()
        for(t in listOf(1700L,2200L,2700L,3200L)) f.observe(sample,true,true,t,t)
        assertTrue(FaceGuideState.from(f,true).greenFrame)
        assertFalse(f.authorizeShutter(f.token,null,null,3200).allowed)
        assertFalse(FaceGuideState.from(f,false).greenFrame)
    }
}
