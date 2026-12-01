package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

/** Runs the production controller, guidance selection, text presenter and final shutter gate together. */
class FacePreparationCycleTest {
    private class Pipeline {
        val flow=FaceCaptureFlow(requiredHoldMs = 1000L).also { it.reset(900) }
        val presenter=FaceGuidancePresenter()
        private val presence=FacePresenceGrace()
        private val history=FaceAlignmentHistory()
        var sequence=0L
        var last: FaceShutterFrame?=null
        var green=false
        var focuses=0
        var shutters=0
        var lastHint: FacePlacementHint?=null
        fun frame(at: Long, now: Long=at, detected: Boolean=true, placed: Boolean=true,
                  sharp: Boolean=true, pitch: Float=0f, light: FaceLightingStatus=FaceLightingStatus.READY,
                  x: Float=.5f): FaceFlowDecision {
            // CameraPreview drops analyzer deliveries in these stages before presentation.
            if(flow.stage in listOf(FaceFlowStage.PAUSED,FaceFlowStage.CAPTURE,FaceFlowStage.VERIFY,FaceFlowStage.SAVE,FaceFlowStage.SAVED))
                return FaceFlowDecision(reason="stage_locked")
            val e=if(detected) FaceFeatureEvidence(0f,pitch,0f,true,true,true,true,.9f,.9f) else null
            val fresh=FaceCaptureRules.isFresh(at,now)
            val grace=presence.observe(if(detected) 1 else 0,fresh,now)
            if(!grace) history.track(if(detected) 1 else null)
            val placement=if(!detected) FacePlacementStatus.NO_FACE else if(placed) FacePlacementStatus.READY else FacePlacementStatus.OFF_CENTER
            val feature=FaceCaptureRules.previewStatus(e)
            val positioned=detected && placed && feature==FaceFeatureStatus.READY && light==FaceLightingStatus.READY
            val sample=if(detected) FaceHoldSample(x,.5f,.4f,.5f,1) else null
            val correction=FacePlacementGuidance.select(fresh,placement,detected,detected,light,feature,
                e?.let { FacePoseRules.guidance(it.yaw,it.pitch,it.roll) } ?: "รอข้อมูล",
                sharp,flow.stage==FaceFlowStage.FOCUS,grace,flow.isPreFocusFrame(at))
            last=FaceShutterFrame(++sequence,at,e,positioned,sharp)
            val pause=grace && history.recentlyQualified(now)
            val decision=flow.observe(sample,positioned,sharp,at,now,pause)
            val ready=FaceShutterRules.assess(last,sequence,now).allowed
            val hint=FaceAttentionCue.guidance(flow,ready,correction);lastHint=hint
            val urgent=!fresh || !detected || feature!=FaceFeatureStatus.READY || (!ready && presenter.current==FaceAttentionCue.INSTRUCTION)
            presenter.update(FaceGuidancePresenter.compact(hint.text),now,urgent || FaceAttentionCue.phaseChanged(hint,presenter.current))
            if(!grace) history.record(placement==FacePlacementStatus.READY,positioned,fresh,now)
            green=ready && flow.frameEligible && (flow.stage==FaceFlowStage.CAPTURE || FaceAttentionCue.preparing(flow,ready))
            if(decision.action==FaceFlowAction.FOCUS) focuses++
            if(decision.action==FaceFlowAction.CAPTURE) {
                assertTrue(flow.authorizeShutter(flow.token,last,sequence,now).allowed)
                shutters++
            }
            return decision
        }
        fun focusDone(at: Long, outcome: String="completed", token: Long=flow.token): Boolean {
            val accepted=flow.completeFocus(token,at,outcome)
            if(accepted) { green=false;presenter.update("รอภาพใหม่หลังโฟกัส กรุณาค้างนิ่ง",at,true) }
            return accepted
        }
        fun expire(at: Long) {
            if(flow.expire(at)) {
                green=false;presenter.update("กำลังรอภาพใบหน้าใหม่ กรุณาค้างนิ่ง",at,true)
            }
        }
    }
    @Test fun continuousFreshFramesAfterFocusReachOneShutterWithConsistentFeedback() {
        val p=Pipeline();p.frame(1000)
        assertFalse(p.green);assertEquals(FaceAttentionCue.FOCUS_INSTRUCTION,p.presenter.current)
        p.frame(1200);assertEquals(1,p.focuses);assertFalse(p.flow.frameEligible)
        assertTrue(p.focusDone(1300))
        p.frame(1250,1400);assertFalse(p.green);assertEquals("pre_focus_frame",p.lastHint?.reason)
        p.frame(1500);assertTrue(p.green);assertEquals(FaceAttentionCue.INSTRUCTION,p.presenter.current)
        p.frame(2000);assertEquals(.5f,p.flow.progress,.001f)
        p.frame(2500);assertEquals(1,p.shutters);assertEquals(1,p.focuses)
        p.frame(2600);assertEquals(1,p.shutters)
    }
    @Test fun expiryAndWaitingMessagesBetweenSlowDeliveriesCannotResetGoodSourceIntervals() {
        val p=Pipeline();p.frame(1000,1300);p.focusDone(1400)
        p.frame(1500,2000);p.expire(2301);assertFalse(p.green);assertFalse(p.flow.frameEligible)
        p.frame(2100,2600);assertEquals(.6f,p.flow.progress,.001f)
        p.expire(2901);assertFalse(p.green)
        p.frame(2700,3200);assertEquals(1,p.shutters);assertEquals(1,p.focuses)
        assertEquals("completed",p.flow.focusOutcome)
    }
    @Test fun transientDetectionLossRevokesGreenButNeverCountsMissingTimeOrRestartsAf() {
        val p=Pipeline();p.frame(1000);p.focusDone(1100);p.frame(1200);p.frame(1700)
        val token=p.flow.token
        p.frame(1900,detected=false,sharp=false)
        assertEquals("transient_no_face",p.lastHint?.reason);assertFalse(p.green)
        assertFalse(p.flow.frameEligible);assertEquals(token,p.flow.token)
        p.frame(2100);assertEquals(.5f,p.flow.progress,.001f);assertEquals(0,p.shutters)
        p.frame(2600);assertEquals(1,p.shutters);assertEquals(1,p.focuses)
    }
    @Test fun movingOutAndBackNeedsCurrentFocusAndIgnoresOldCallbacks() {
        val p=Pipeline();p.frame(1000);val old=p.flow.token;p.focusDone(1100)
        p.frame(1200);p.frame(1700);p.frame(1900,placed=false,x=.65f)
        assertFalse(p.green);assertEquals(0f,p.flow.progress,0f);assertFalse(p.focusDone(2000,token=old))
        p.frame(2100);val current=p.flow.token
        assertEquals(2,p.focuses);assertFalse(p.focusDone(2200,"timeout",old))
        assertEquals(current,p.flow.token);assertTrue(p.focusDone(2300))
        p.frame(2400);p.frame(2900);p.frame(3400);assertEquals(1,p.shutters)
    }
    @Test fun lateFocusCompletionCannotRetryAfUsingAnImageFromBeforeCompletion() {
        val p=Pipeline();p.frame(1000);val token=p.flow.token
        p.focusDone(3500,"timeout")
        p.frame(3400,3600,sharp=false)
        assertEquals(1,p.focuses);assertEquals(token,p.flow.token)
        assertFalse(p.green);assertFalse(p.flow.frameEligible);assertEquals("pre_focus_frame",p.flow.reason)
        p.frame(3700);p.frame(4200);p.frame(4700);assertEquals(1,p.shutters)
    }
    @Test fun unsuccessfulOrUnsupportedFocusNeverBypassesFreshnessOrSharpness() {
        for(outcome in listOf("unconfirmed","timeout","unsupported","unavailable")) {
            val p=Pipeline();p.frame(1000);val token=p.flow.token;p.focusDone(2500,outcome)
            assertEquals(outcome,p.flow.focusOutcome);assertFalse(p.focusDone(2550,"completed",token))
            p.frame(2400,2600);assertFalse(p.green);assertEquals(0,p.shutters)
            p.frame(2700,sharp=false);assertFalse(p.green);assertEquals(0,p.shutters)
            p.expire(3600);assertFalse(p.green)
            p.frame(3700);p.frame(4200);p.frame(4700)
            assertEquals(1,p.shutters);assertEquals(1,p.focuses)
        }
    }
    @Test fun poseThenLightGuidanceNeverHidesTheRemainingBlockOrStartsAfEarly() {
        val p=Pipeline()
        p.frame(1000,pitch=-30f,light=FaceLightingStatus.BACKLIT)
        assertEquals("pose",p.lastHint?.reason);assertEquals(0,p.focuses);assertFalse(p.green)
        p.frame(1500,light=FaceLightingStatus.BACKLIT)
        p.frame(2000,light=FaceLightingStatus.BACKLIT)
        assertEquals("light_BACKLIT",p.lastHint?.reason)
        assertEquals(FaceGuidancePresenter.compact(FaceLightingStatus.BACKLIT.message),p.presenter.current)
        assertEquals(0,p.focuses);assertEquals(0,p.shutters)
        p.frame(2500);assertEquals(1,p.focuses);assertFalse(p.green)
        p.focusDone(2600);p.frame(2700);p.frame(3200);p.frame(3700);assertEquals(1,p.shutters)
    }
    @Test fun lifecycleInvalidatesCallbacksAndLongGapCannotReusePreviousHold() {
        val p=Pipeline();p.frame(1000);val old=p.flow.token;p.focusDone(1100)
        p.frame(1200);p.frame(1700);p.expire(2600);p.frame(2800)
        assertEquals(0,p.shutters);assertEquals(0f,p.flow.progress,0f)
        assertEquals("restart_source_gap",p.flow.holdReason)
        p.flow.reset(3000,true);assertFalse(p.focusDone(3100,token=old))
        p.frame(3200);assertEquals(0,p.shutters)
        p.flow.reset(4000);p.frame(4100);p.focusDone(4200)
        p.frame(4300);p.frame(4800);p.frame(5300);assertEquals(1,p.shutters)
    }
}
