package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FaceFastPipelineTest {
    private fun evidence()=FaceFeatureEvidence(0f,0f,0f,false,false,false,false,null,null)
    @Test fun previewCanAlignWithoutAccessoryOrLandmarkResultsButPhotoChecksRemainStrict() {
        assertEquals(FaceFeatureStatus.READY,FaceCaptureRules.previewStatus(evidence()))
        assertNotEquals(FaceFeatureStatus.READY,FaceCaptureRules.featureStatus(evidence()))
        val f=FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        val s=FaceHoldSample(.5f,.5f,.5f,.6f,1)
        assertEquals(FaceFlowAction.FOCUS,f.observe(s,true,true,1000,1000).action)
        f.completeFocus(f.token,1100)
        f.observe(s,true,true,1200,1200); f.observe(s,true,true,1700,1700)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(s,true,true,2200,2200).action)
        assertFalse(f.saved(f.token))
    }
    @Test fun overLimitOrUnknownAnglesNeverAuthorizeFastCapture() {
        assertEquals(FaceFeatureStatus.TURN_FORWARD,FaceCaptureRules.previewStatus(evidence().copy(pitch=26f)))
        assertEquals(FaceFeatureStatus.UNKNOWN,FaceCaptureRules.previewStatus(evidence().copy(yaw=Float.NaN)))
        assertEquals(FaceFeatureStatus.UNKNOWN,FaceCaptureRules.previewStatus(null))
    }
    @Test fun rejectedPhotoStaysPausedUntilExplicitRetryAndCannotAcceptOldCompletion() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L); f.reset(900)
        val s=FaceHoldSample(.5f,.5f,.5f,.6f,1)
        f.observe(s,true,true,1000,1000); f.completeFocus(f.token,1100)
        f.observe(s,true,true,1200,1200); f.observe(s,true,true,1700,1700)
        f.observe(s,true,true,2200,2200); val old=f.token; assertTrue(f.jpegReceived(old))
        f.reset(2300,true)
        for(at in 2400L..4000L step 100L) assertEquals(FaceFlowAction.NONE,f.observe(s,true,true,at,at).action)
        assertFalse(f.saved(old)); assertFalse(f.saving(old))
        f.reset(4100)
        assertEquals(FaceFlowAction.FOCUS,f.observe(s,true,true,4200,4200).action)
    }
}
