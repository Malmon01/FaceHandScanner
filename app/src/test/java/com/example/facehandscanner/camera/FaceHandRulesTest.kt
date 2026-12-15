package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CancellationException

/** Geometry/controller regressions, not claims about the model detecting a real partial finger. */
class FaceHandRulesTest {
    @get:Rule val temp=TemporaryFolder()
    private val face=FaceHandRules.Box(.4,.3,.6,.6)
    private val guide=FaceHandRules.Box(.3,.2,.7,.7)
    private val clear=FaceHandRules.Decision(FaceHandRules.State.CLEAR,"detector_returned_no_hands")
    private val near=FaceHandRules.Decision(FaceHandRules.State.NEAR,"hand_in_face_vicinity")
    private val pose=FaceFeatureEvidence(0f,0f,0f,true,true,true,true,1f,1f)
    private val sample=FaceHoldSample(.5f,.5f,.3f,.4f,1)
    private fun scan(hands: List<List<FaceHandPoint>> = emptyList())=
        FaceHandScan(1,1000,640,480,FaceHandScanStatus.AVAILABLE,hands,"completed")
    // A real-size hand (span 0.2, >= MIN_HAND_TO_FACE_RATIO of the test face) whose wrist is at (x,y) and whose
    // other points run straight outward, away from the guide centre, so the size never adds zone contact.
    private fun hand(x: Double,y: Double): List<FaceHandPoint> {
        val dx=x-.5;val dy=y-.45;val len=kotlin.math.hypot(dx,dy)
        val ux=if(len==0.0) 1.0 else dx/len;val uy=if(len==0.0) 0.0 else dy/len
        return List(21) { i -> FaceHandPoint(x+ux*.2*i/20,y+uy*.2*i/20) }
    }
    @Test fun diagnosticZonesDoNotChangeDecisions() {
        for((point,zone) in listOf((.5 to .5) to "face_margin",(.33 to .45) to "guide_oval",(.1 to .9) to null)) {
            val input=scan(listOf(hand(point.first,point.second)))
            val logs=mutableListOf<String>()
            assertEquals(FaceHandRules.assess(input,face,guide),FaceHandRules.assess(input,face,guide,onNear = { logs+=it }))
            if(zone==null) assertTrue(logs.isEmpty()) else {
                assertEquals(1,logs.size);assertTrue(logs.single().contains("zone=$zone "))
            }
        }
    }
    private val loggedEar = listOf(
        .6789182 to .5517008,.6895878 to .5314092,.6974016 to .5129146,.7029533 to .5011241,.7067516 to .4982960,
        .6944226 to .5248258,.6960745 to .5118789,.6991221 to .5043580,.7005692 to .5015827,.6926199 to .5367482,
        .6921297 to .5295811,.6919846 to .5244741,.6903296 to .5217640,.6898471 to .5500961,.6876437 to .5520717,
        .6858132 to .5496581,.6840864 to .5460477,.6884660 to .5636509,.6851238 to .5712717,.6827670 to .5690708,
        .6827887 to .5634107
    ).map { FaceHandPoint(it.first,it.second) }
    private val loggedFace=FaceHandRules.Box(.30916666666666665,.34,.7008333333333333,.738125)
    private val loggedGuide=FaceHandRules.Box(.165,.16081249237060546,.835,.8391874694824218)
    @Test fun earSizedHandOnFaceEdgeIsIgnored() {
        val ignored=mutableListOf<String>();val nearLogs=mutableListOf<String>()
        val result=FaceHandRules.assess(scan(listOf(loggedEar)).copy(width=1200,height=1600),loggedFace,loggedGuide,
            onNear={ nearLogs+=it },onIgnored={ ignored+=it })
        assertEquals(FaceHandRules.State.CLEAR,result.state)
        assertEquals("detected_hands_outside_face_vicinity",result.reason)
        assertEquals(1,ignored.size);assertTrue(nearLogs.isEmpty())
    }
    @Test fun realHandSizeNearFaceIsStillBlocked() {
        val anchor=loggedEar.first()
        val hand=loggedEar.map { FaceHandPoint(anchor.x+(it.x-anchor.x)*3.0,anchor.y+(it.y-anchor.y)*3.0) }
        assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(hand)).copy(width=1200,height=1600),loggedFace,loggedGuide).state)
    }
    private fun frame(at: Long,seq: Long=at,decision: FaceHandRules.Decision=clear)=
        FaceShutterFrame(seq,at,pose,true,true,FaceHandRules.Permit(seq,at,decision),true)
    @Test fun noHandsIsClearOnlyAfterSuccessfulCompleteDetectionAndValidCoordinates() {
        assertTrue(FaceHandRules.assess(scan(),face,guide).allowed)
        assertFalse(FaceHandRules.assess(null,face,guide).allowed)
        assertFalse(FaceHandRules.assess(scan().copy(status=FaceHandScanStatus.UNAVAILABLE),face,guide).allowed)
        assertFalse(FaceHandRules.assess(scan(),face,null).allowed)
        assertFalse(FaceHandRules.assess(scan().copy(width=0),face,guide).allowed)
    }
    @Test fun faceMarginAndGuideOvalAreProtectedButFarHandIsAllowed() {
        for(p in listOf(.5 to .5,.33 to .45,.5 to .21,.39 to .28))
            assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(hand(p.first,p.second))),face,guide).state)
        assertTrue(FaceHandRules.assess(scan(listOf(hand(.1,.9))),face,guide).allowed)
    }
    @Test fun darkAreaOutsideTheOvalIsNotProtected() {
        // Guide box corners and the band just outside the oval (previously the box +10% margin).
        for(p in listOf(.31 to .21,.69 to .69,.31 to .69,.27 to .5,.5 to .19))
            assertTrue(FaceHandRules.assess(scan(listOf(hand(p.first,p.second))),face,guide).allowed)
        // A finger reaching from the corner into the oval is still blocked.
        val h=hand(.31,.21).toMutableList();h[8]=FaceHandPoint(.36,.3)
        assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(h)),face,guide).state)
        // A segment crossing the oval with both ends in the dark corners is blocked.
        val s=hand(.31,.21).toMutableList();s[1]=FaceHandPoint(.69,.21);s[2]=FaceHandPoint(.69,.69)
        assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(s)),face,guide).state)
    }
    @Test fun segmentCrossingRegionIsBlockedEvenWithEndpointsOutside() {
        val h=hand(.05,.5).toMutableList();h[1]=FaceHandPoint(.95,.5)
        assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(h)),face,guide).state)
    }
    @Test fun palmCoveringRegionIsBlockedWithoutBoundingBoxEvidence() {
        val h=hand(.05,.05).toMutableList()
        listOf(0,1,5,9,13,17).zip(listOf(.1 to .1,.9 to .1,.95 to .5,.9 to .9,.1 to .9,.05 to .5))
            .forEach { (i,p)->h[i]=FaceHandPoint(p.first,p.second) }
        assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(h)),face,guide).state)
    }
    @Test fun secondHandAndInvalidLandmarksCannotBeIgnored() {
        assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(hand(.05,.9),hand(.5,.5))),face,guide).state)
        for(h in listOf(hand(.5,.5).dropLast(1),hand(.5,.5).toMutableList().apply { this[8]=FaceHandPoint(Double.NaN,.5) }))
            assertEquals(FaceHandRules.State.UNAVAILABLE,FaceHandRules.assess(scan(listOf(h)),face,guide).state)
    }
    @Test fun normalizedGeometryIsIndependentOfResolutionAndConsistentUnderMirrorAndQuarterTurn() {
        val h=hand(.33,.4)
        fun mirror(p: FaceHandPoint)=FaceHandPoint(1-p.x,p.y)
        fun rotate(p: FaceHandPoint)=FaceHandPoint(1-p.y,p.x)
        fun transform(b: FaceHandRules.Box,f: (FaceHandPoint)->FaceHandPoint): FaceHandRules.Box {
            val ps=b.corners().map(f)
            return FaceHandRules.Box(ps.minOf { it.x },ps.minOf { it.y },ps.maxOf { it.x },ps.maxOf { it.y })
        }
        for(size in listOf(320 to 240,960 to 1280)) {
            assertEquals(FaceHandRules.State.NEAR,FaceHandRules.assess(scan(listOf(h)).copy(width=size.first,height=size.second),face,guide).state)
            for(f in listOf(::mirror,::rotate)) assertEquals(FaceHandRules.State.NEAR,
                FaceHandRules.assess(scan(listOf(h.map(f))),transform(face,f),transform(guide,f)).state)
        }
    }
    @Test fun staleFutureMissingOrDifferentFrameHandEvidenceCannotAuthorizeShutter() {
        val good=frame(1000,7)
        assertTrue(FaceShutterRules.assess(good,7,1800).allowed)
        for(bad in listOf(good.copy(handCheck=null),good.copy(handCheck=FaceHandRules.Permit(6,1000,clear)),
            good.copy(handCheck=FaceHandRules.Permit(7,999,clear)),good.copy(handCheck=FaceHandRules.Permit(7,1000,near))))
            assertFalse(FaceShutterRules.assess(bad,7,1200).allowed)
        assertFalse(FaceShutterRules.assess(good,7,1801).allowed)
        assertFalse(FaceShutterRules.assess(good,7,999).allowed)
        assertFalse(FaceShutterRules.assess(good,8,1200).allowed)
    }
    @Test fun handDuringFocusResetsHistoryAndOldCallbackThenFreshClearFramesCanCaptureOnce() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        assertEquals(FaceFlowAction.FOCUS,f.observe(sample,true,true,1000,1000).action)
        val old=f.token
        assertFalse(FaceShutterRules.assess(frame(1050,decision=near),1050,1050).allowed)
        f.reset(1050) // Same hard reset used by CameraPreview on a hand blocker.
        assertFalse(f.completeFocus(old,1100));assertEquals(0f,f.progress,0f)
        assertFalse(f.authorizeShutter(old,frame(1000),1000,1200).allowed)
        assertEquals(FaceFlowAction.FOCUS,f.observe(sample,true,true,1200,1200).action)
        assertTrue(f.completeFocus(f.token,1300))
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,1400,1400).action)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,1900,1900).action)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2400,2400).action)
        assertTrue(f.authorizeShutter(f.token,frame(2400),2400,2400).allowed)
        assertTrue(f.jpegReceived(f.token));assertFalse(f.jpegReceived(f.token))
    }
    @Test fun newlyDetectedHandAfterHoldImmediatelyRevokesFinalShutter() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        f.observe(sample,true,true,1000,1000);f.completeFocus(f.token,1100)
        f.observe(sample,true,true,1200,1200);f.observe(sample,true,true,1700,1700)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,2200,2200).action)
        assertFalse(f.authorizeShutter(f.token,frame(2200,decision=near),2200,2200).allowed)
        assertEquals(FaceFlowStage.ALIGN,f.stage);assertEquals(0f,f.progress,0f)
    }
    @Test fun unknownHandRestartsHoldButKeepsFocusTokenSoSlowInferenceCannotLoop() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900)
        assertEquals(FaceFlowAction.FOCUS,f.observe(sample,true,true,1000,1000).action)
        val focus=f.token
        f.revoke("hand_hand_stale_or_pending")
        assertEquals(focus,f.token);assertTrue(f.completeFocus(focus,1100))
        f.observe(sample,true,true,1200,1200);f.observe(sample,true,true,1700,1700)
        f.revoke("hand_hand_stale_or_pending")
        assertFalse(f.frameEligible);assertEquals(0f,f.progress,0f)
        // Stillness before the unknown frame cannot complete the hold.
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2200,2200).action)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,2700,2700).action)
        assertEquals(FaceFlowAction.CAPTURE,f.observe(sample,true,true,3200,3200).action)
        f.revoke("hand_hand_stale_or_pending") // Shutter stage is owned by authorizeShutter.
        assertEquals(FaceFlowStage.CAPTURE,f.stage)
        assertTrue(f.authorizeShutter(f.token,frame(3200),3200,3200).allowed)
    }
    @Test fun lifecycleResetRejectsOldHandPermitEvenIfItsTimestampHasNotExpired() {
        val f=FaceCaptureFlow(requiredHoldMs = 1000L);f.reset(900);f.observe(sample,true,true,1000,1000)
        val old=f.token;f.reset(1050,true);assertFalse(f.completeFocus(old,1060))
        f.reset(1100)
        assertEquals(FaceFlowAction.NONE,f.observe(sample,true,true,1000,1150).action)
        assertFalse(f.authorizeShutter(old,frame(1000),1000,1150).allowed)
    }
    @Test fun nearUnknownAndInferenceErrorNeverReachRealFileCommit() {
        for(d in listOf(near,FaceHandRules.Decision(FaceHandRules.State.UNAVAILABLE,"not_ready"))) {
            val root=temp.newFolder();val p=FaceSavePermit();var called=false
            assertThrows(FacePhotoRejected::class.java) { FaceHandJpegGate.verifyThenSave(p,{d}) {
                called=true;FaceCaptureFiles.commit(root,p) { _,file->file.writeBytes(byteArrayOf(1)) }
            } }
            assertFalse(called);assertFalse(root.walkTopDown().any { it.isFile })
        }
        var committed=false
        assertThrows(FacePhotoRejected::class.java) { FaceHandJpegGate.verifyThenSave(FaceSavePermit(),{error("inference failed")}) { committed=true } }
        assertFalse(committed)
    }
    @Test fun jpegClearCannotSkipFaceOccAndItsUnavailabilityBlocksCommit() {
        val root=temp.newFolder();val p=FaceSavePermit();var handCalls=0;var wrote=false
        assertThrows(FacePhotoRejected::class.java) { FaceHandJpegGate.verifyThenSave(p,{ handCalls++;clear }) {
            FaceOccJpegGate.verifyThenSave(p,{FaceOccRules.unavailable("uncertain_cheek")}) {
                wrote=true;FaceCaptureFiles.commit(root,p) { _,file->file.writeBytes(byteArrayOf(1)) }
            }
        } }
        assertEquals(1,handCalls);assertFalse(wrote);assertFalse(root.walkTopDown().any { it.isFile })
    }
    @Test fun clearJpegCommitsOnceButCancellationDuringDetectionCannotCommit() {
        val root=temp.newFolder();val p=FaceSavePermit();var calls=0
        val saved=FaceHandJpegGate.verifyThenSave(p,{clear}) {
            calls++;FaceCaptureFiles.commit(root,p) { _,file->file.writeBytes(byteArrayOf(1)) }
        }
        assertEquals(1,calls);assertTrue(saved.face.exists())
        val cancelled=FaceSavePermit()
        assertThrows(CancellationException::class.java) { FaceHandJpegGate.verifyThenSave(cancelled,{cancelled.cancel();clear}) { calls++ } }
        assertEquals(1,calls)
        assertThrows(CancellationException::class.java) { FaceHandJpegGate.verifyThenSave(FaceSavePermit(),{throw CancellationException()}) { calls++ } }
        assertEquals(1,calls)
    }
}
