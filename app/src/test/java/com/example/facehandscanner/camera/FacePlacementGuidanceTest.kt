package com.example.facehandscanner.camera

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.*
import org.junit.Test

class FacePlacementGuidanceTest {
    private fun hint(placement: FacePlacementStatus? = FacePlacementStatus.READY, fresh: Boolean=true,
                     feature: FaceFeatureStatus=FaceFeatureStatus.READY, grace: Boolean=false, preFocus: Boolean=false) =
        FacePlacementGuidance.select(fresh,placement,true,true,FaceLightingStatus.READY,feature,
            "ตั้งหน้าตรง",true,false,grace,preFocus)
    @Test fun missingDetectionWithUnknownFeaturesUsesNeutralGraceInsteadOfMovement() {
        val grace=FacePresenceGrace();grace.observe(1,true,1000)
        val h=hint(FacePlacementStatus.NO_FACE,feature=FaceFeatureStatus.UNKNOWN,grace=grace.observe(0,true,1200))
        assertEquals("transient_no_face",h.reason)
        assertFalse(h.text.contains("วางใบหน้า"));assertFalse(h.text.contains("ขยับ"))
        assertEquals("no_face",hint(FacePlacementStatus.NO_FACE,feature=FaceFeatureStatus.UNKNOWN,
            grace=grace.observe(0,true,1601)).reason)
        assertFalse(FaceGuidancePresenter.compact(FacePlacementStatus.NO_FACE.message).contains("วางใบหน้า"))
    }
    @Test fun staleUnmappedAndPostFocusWaitNeverTellUserToMove() {
        for(h in listOf(hint(fresh=false),hint(placement=null),hint(preFocus=true))) {
            assertFalse(h.text.contains("ขยับ"));assertFalse(h.text.contains("วางใบหน้า"))
            assertNotEquals(FaceAttentionCue.INSTRUCTION,h.text)
        }
        assertEquals("stale_frame",hint(FacePlacementStatus.NO_FACE,fresh=false).reason)
        assertEquals("transform_pending",hint(placement=null).reason)
    }
    @Test fun placementFailuresKeepTheirSpecificDirectionAndSizeMessage() {
        for(status in listOf(FacePlacementStatus.TOO_CLOSE,FacePlacementStatus.TOO_FAR,
            FacePlacementStatus.MOVE_UP,FacePlacementStatus.MOVE_DOWN,FacePlacementStatus.OFF_CENTER,
            FacePlacementStatus.MULTIPLE_FACES)) assertEquals(status.message,hint(status).text)
    }
    @Test fun missingFrameWithdrawsPermissionEvenIfOldReadyTextIsStillVisible() {
        val flow=FaceCaptureFlow(requiredHoldMs = 1000L);flow.reset(900)
        val sample=FaceHoldSample(.5f,.5f,.4f,.5f,1)
        flow.observe(sample,true,true,1000,1000);flow.completeFocus(flow.token,1100)
        flow.observe(sample,true,true,1200,1200);flow.observe(sample,true,true,1600,1600)
        val p=FaceGuidancePresenter();p.update(FaceAttentionCue.INSTRUCTION,1600,true)
        val h=hint(FacePlacementStatus.NO_FACE,feature=FaceFeatureStatus.UNKNOWN,grace=true)
        p.update(h.text,1700) // pacing can still show the old text, but cannot grant capture
        assertEquals(FaceAttentionCue.INSTRUCTION,p.current)
        assertEquals(FaceFlowAction.NONE,flow.observe(null,false,false,1700,1700,canPause=true).action)
        assertFalse(flow.frameEligible)
        assertFalse(FaceShutterRules.assess(FaceShutterFrame(2,1700,
            FaceFeatureEvidence(0f,0f,0f,true,true,true,true,.9f,.9f),false,false),2,1700).allowed)
    }
    @Test fun preFocusFrameWaitsAndFreshGoodSequenceStillCapturesExactlyOnce() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900);val sample=FaceHoldSample(.5f,.5f,.4f,.5f,1)
        assertEquals(FaceFlowAction.FOCUS,f.observe(sample,true,true,1000,1000).action)
        assertTrue(f.completeFocus(f.token,1300))
        assertTrue(f.isPreFocusFrame(1200))
        assertEquals("pre_focus_frame",hint(preFocus=f.isPreFocusFrame(1200)).reason)
        assertEquals("pre_focus_frame",f.observe(sample,true,true,1200,1400).reason)
        assertFalse(f.isPreFocusFrame(1400))
        for(t in listOf(1400L,1900L)) assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,t,t).action)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2400,2400).action)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2500,2500).action)
    }
    @Test fun boundaryTextCanSettleWithoutChangingPlacementThresholds() {
        val g=Rect(0f,0f,100f,100f)
        fun face(w:Float)=Rect(50-w/2,12f,50+w/2,88f)
        assertEquals(FacePlacementStatus.READY,FacePlacementRules.assess(listOf(face(60f)),g))
        assertEquals(FacePlacementStatus.TOO_FAR,FacePlacementRules.assess(listOf(face(59.9f)),g))
        assertEquals(FacePlacementStatus.READY,FacePlacementRules.assess(listOf(face(95f)),g))
        assertEquals(FacePlacementStatus.TOO_CLOSE,FacePlacementRules.assess(listOf(face(95.1f)),g))
        val p=FaceGuidancePresenter();p.update(hint(FacePlacementStatus.TOO_FAR).text,1000)
        for(t in 1100L..2900L step 100L) assertNull(p.update(hint(if(t%200L==0L)
            FacePlacementStatus.TOO_CLOSE else FacePlacementStatus.TOO_FAR).text,t))
    }
}
