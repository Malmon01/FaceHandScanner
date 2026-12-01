package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FacePresenceGraceTest {
    @Test fun initialAbsenceAndLongAbsenceAreNotHidden() {
        val grace=FacePresenceGrace()
        assertFalse(grace.observe(0,true,1000))
        assertFalse(grace.observe(1,true,1100))
        assertTrue(grace.observe(0,true,1700))
        assertFalse(grace.observe(0,true,1701))
        assertFalse(grace.observe(0,true,1800))
    }
    @Test fun staleUnmappedAndMultipleFaceResultsNeverGetGrace() {
        for (count in listOf<Int?>(null,2,-1)) {
            val grace=FacePresenceGrace();grace.observe(1,true,1000)
            assertFalse(grace.observe(count,true,1100))
            assertFalse(grace.observe(0,true,1200))
        }
        val grace=FacePresenceGrace();grace.observe(1,true,1000)
        assertFalse(grace.observe(0,false,1100))
        assertFalse(grace.observe(0,true,1200))
    }
    @Test fun absentFramesCannotExtendTheirOwnGraceAndResetDropsHistory() {
        val grace=FacePresenceGrace();grace.observe(1,true,1000)
        for(t in listOf(1200L,1400L,1600L)) assertTrue(grace.observe(0,true,t))
        assertFalse(grace.observe(0,true,1601))
        grace.observe(1,true,1700);grace.reset()
        assertFalse(grace.observe(0,true,1800))
    }
    @Test fun missingFacePausesButNeverAuthorizesCaptureOrCountsMissingTime() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        val sample=FaceHoldSample(.5f,.5f,.4f,.5f,1)
        f.observe(sample,true,true,1000,1000);f.completeFocus(f.token,1100)
        f.observe(sample,true,true,1200,1200);f.observe(sample,true,true,1700,1700)
        assertEquals(.5f,f.progress,.001f)
        assertEquals(FaceFlowAction.NONE,f.observe(null,false,false,1900,1900,canPause=true).action)
        assertFalse(f.frameEligible);assertFalse(f.framePrepared)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2100,2100).action)
        assertEquals(.5f,f.progress,.001f)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2600,2600).action)
    }
    @Test fun anOldInstructionCannotAuthorizeMissingOrBadFrames() {
        // Display pacing is intentionally outside FaceCaptureFlow after the cycle fix.
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        val sample=FaceHoldSample(.5f,.5f,.4f,.5f,1)
        f.observe(sample,true,true,1000,1000);f.completeFocus(f.token,1100)
        f.observe(sample,true,true,1200,1200);f.observe(sample,true,true,1700,1700)
        val p=FaceGuidancePresenter();p.update(FaceAttentionCue.INSTRUCTION,1700,true)
        p.update("กำลังตรวจใบหน้าอีกครั้ง กรุณาค้างนิ่ง",1800)
        assertEquals(FaceAttentionCue.INSTRUCTION,p.current)
        assertEquals(FaceFlowAction.NONE,f.observe(null,false,false,1800,1800,canPause=true).action)
        assertFalse(f.frameEligible)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2000,2000).action)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2500,2500).action)
    }
}
