package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceAttentionCueTest {
    @Test fun focusCompletionCannotReviveReadyCueFromHistoricalQualification() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        val face=FaceHoldSample(.5f,.5f,.4f,.5f,1)
        f.observe(face,true,true,1000,1000)
        assertFalse(FaceAttentionCue.preparing(f,true)) // AF pending is not ready-to-capture
        // Newer frame already failed pose/position while AF was in flight.
        f.observe(face,false,true,1050,1050)
        assertFalse(f.frameEligible)
        f.completeFocus(f.token,1100)
        assertFalse(FaceAttentionCue.preparing(f,true))
        assertFalse(f.frameEligible)
        assertFalse(FaceAttentionCue.preparing(f,false))
        f.expire(1900)
        assertFalse(FaceAttentionCue.preparing(f,true))
        f.reset(2000,true)
        assertFalse(FaceAttentionCue.preparing(f,true))
    }
}
