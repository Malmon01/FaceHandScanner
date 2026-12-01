package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceCaptureFlowTest {
    @Test fun borderlinePosePausesWithoutShutterAndRequiresAnotherGoodInterval() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        frame(f,1000);f.completeFocus(f.token,1100)
        frame(f,1200);frame(f,1800)
        assertEquals(.6f,f.progress,.001f)
        assertEquals(FaceFlowAction.NONE,f.observe(face(),false,true,2400,2400,canPause=true).action)
        assertFalse(f.frameEligible);assertFalse(f.framePrepared);assertTrue(f.softlyPaused)
        assertEquals(.6f,f.progress,.001f)
        assertEquals(FaceFlowAction.NONE,frame(f,3000).action)
        assertEquals(.6f,f.progress,.001f)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,3600).action)
    }
    @Test fun hardQualityFailureStillDiscardsAllHold() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        frame(f,1000);f.completeFocus(f.token,1100);frame(f,1200);frame(f,1800)
        f.observe(face(),false,true,2000,2000,canPause=false)
        assertFalse(f.softlyPaused);assertEquals(0f,f.progress,0f)
        assertEquals(FaceFlowAction.NONE,frame(f,2200).action)
        assertEquals(0f,f.progress,0f)
    }
    @Test fun retakeAfterSavedCanCaptureAgainAndRejectsOldSaveCallbacks() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); f.completeFocus(f.token,1100)
        frame(f,1200); frame(f,1700)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,2200).action)
        val old = f.token
        assertTrue(f.jpegReceived(old)); assertTrue(f.saving(old)); assertTrue(f.saved(old))

        f.reset(3000) // same controller, no camera switch or new controller
        assertFalse(f.jpegReceived(old)); assertFalse(f.saving(old)); assertFalse(f.saved(old))
        assertEquals(FaceFlowAction.FOCUS,frame(f,3100).action)
        assertTrue(f.completeFocus(f.token,3200))
        frame(f,3300); frame(f,3800)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,4300).action)
        val current = f.token
        assertTrue(f.jpegReceived(current)); assertTrue(f.saving(current)); assertTrue(f.saved(current))
    }
    @Test fun photoCannotBecomeSavedUntilVerificationAndSavingStagesComplete() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); f.completeFocus(f.token,1100)
        frame(f,1200); frame(f,1700)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,2200).action)
        val token=f.token
        assertFalse(f.saved(token)); assertFalse(f.saving(token))
        assertTrue(f.jpegReceived(token))
        assertFalse(f.saved(token))
        f.reset(2300,true) // rejected photo: stop, require explicit retry
        assertFalse(f.saving(token)); assertFalse(f.saved(token))
        assertEquals(FaceFlowAction.NONE,frame(f,2500).action)
    }
    private fun face(id: Int = 1) = FaceHoldSample(0.5f,0.5f,0.4f,0.5f,id)
    private fun frame(f: FaceCaptureFlow, at: Long, ready: Boolean = true, id: Int = 1,
                      now: Long = at) = f.observe(face(id),ready,true,at,now)

    @Test fun readyFocusFreshHoldShutterJpegSaveHappensExactlyOnce() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        assertEquals(FaceFlowAction.FOCUS,frame(f,1000).action)
        val focus = f.token
        assertEquals(FaceFlowAction.NONE,frame(f,1200).action)
        assertTrue(f.completeFocus(focus,1300))
        assertFalse(f.completeFocus(focus,1400)) // a late timeout must not reset hold
        assertEquals(FaceFlowAction.NONE,frame(f,1500).action)
        assertEquals(FaceFlowAction.NONE,frame(f,2000).action)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,2500).action)
        val shutter = f.token
        assertEquals(FaceFlowAction.NONE,frame(f,2600).action)
        assertFalse(f.jpegReceived(focus))
        assertTrue(f.jpegReceived(shutter)); assertTrue(f.saving(shutter)); assertTrue(f.saved(shutter))
        assertEquals(FaceFlowStage.SAVED,f.stage)
        assertEquals(FaceFlowAction.NONE,frame(f,3000).action)
    }

    @Test fun timeoutThenNewFramesReachHoldWithoutAnAutofocusLoop() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); val focus = f.token
        f.expire(1900)
        assertEquals(FaceFlowStage.FOCUS,f.stage)
        assertTrue(f.completeFocus(focus,2500)) // actual timeout callback
        assertEquals("pre_focus_frame",frame(f,2400,now=2600).reason)
        for(t in listOf(2600L,3100L)) assertEquals(FaceFlowAction.NONE,frame(f,t).action)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,3600).action)
    }

    @Test fun recordedAccessoryLightEyeFailuresBlockButDoNotRestartFocus() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); val focus = f.token
        frame(f,1300,false) // HAT/TOO_DARK from device recording
        assertFalse(f.frameEligible)
        assertEquals(focus,f.token); assertTrue(f.completeFocus(focus,1500))
        frame(f,1600); frame(f,1900,false) // UNCERTAIN/EYES_UNAVAILABLE
        assertEquals(FaceFlowStage.HOLD,f.stage); assertEquals(focus,f.token)
        frame(f,2100); frame(f,2600)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,3100).action)
    }

    @Test fun newPersonCannotReuseFocusOrHoldAndOldCallbacksAreIgnored() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); val old = f.token; f.completeFocus(old,1100)
        frame(f,1200); frame(f,1700)
        assertEquals(FaceFlowAction.FOCUS,frame(f,2000,id=2).action)
        assertFalse(f.completeFocus(old,2100))
        assertTrue(f.completeFocus(f.token,2200))
        frame(f,2300,id=2); frame(f,2800,id=2)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,3300,id=2).action)
    }

    @Test fun staleDuplicateInvalidAndLifecycleCannotAuthorizeCapture() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); val old=f.token; f.completeFocus(old,1100)
        frame(f,1200); frame(f,1600)
        assertEquals("old_frame",frame(f,1200,now=1700).reason)
        assertEquals("stale_frame",frame(f,1800,now=2700).reason)
        assertEquals(0f,f.progress,0f)
        assertEquals(FaceFlowAction.NONE,frame(f,2800,false).action)
        f.reset(3000,true)
        assertFalse(f.completeFocus(old,3100)); assertFalse(f.jpegReceived(old))
        assertEquals(FaceFlowAction.NONE,frame(f,3200).action)
        f.reset(4000)
        assertEquals("old_frame",frame(f,3900,now=4100).reason)
        assertEquals(FaceFlowAction.FOCUS,frame(f,4200).action)
    }

    @Test fun freshSlowResultsStillAccumulateAfterPermissionExpiresBetweenDeliveries() {
        // Device: processing 300–600ms; previous result expires before the next arrives.
        // History can be compared, but no expired frame may authorize the shutter.
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000,now=1300); f.completeFocus(f.token,1400)
        assertEquals(FaceFlowAction.NONE,frame(f,1500,now=2000).action)
        f.expire(2301); assertFalse(f.frameEligible); assertEquals(0f,f.progress,0f)
        assertEquals(FaceFlowAction.NONE,frame(f,2100,now=2600).action)
        f.expire(2901); assertFalse(f.frameEligible); assertEquals(0f,f.progress,0f)
        assertEquals(FaceFlowAction.CAPTURE,frame(f,2700,now=3200).action)
    }

    @Test fun aLongSourceGapCannotReuseHistoricalHold() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); f.completeFocus(f.token,1100)
        frame(f,1200); frame(f,1700); f.expire(2600)
        assertEquals(FaceFlowAction.NONE,frame(f,2800).action)
        assertEquals(0f,f.progress,0f)
    }

    @Test fun sharpnessCannotBeBypassedByFocusTimeout() {
        val f = FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        frame(f,1000); f.completeFocus(f.token,2500)
        var refocus = 0
        for(t in 2600L..4600L step 500L) {
            val decision = f.observe(face(),true,false,t,t)
            assertNotEquals(FaceFlowAction.CAPTURE,decision.action)
            assertFalse(f.frameEligible)
            if (decision.action == FaceFlowAction.FOCUS) {
                refocus++
                f.completeFocus(f.token,t+1)
            }
        }
        assertEquals(1,refocus) // persistent blur may retry AF, quality flicker alone may not
        assertEquals(0f,f.progress,0f)
    }
}
