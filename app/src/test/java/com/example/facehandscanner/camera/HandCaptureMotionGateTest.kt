package com.example.facehandscanner.camera
import android.graphics.PointF
import org.junit.Assert.*
import org.junit.Test

class HandCaptureMotionGateTest {
    private fun frame(at: Long, shift: Float=0f)=HandFrameResult(handCount=1,analysisStartedAtMs=at,
        handSides=listOf(HandSide.RIGHT),handPoses=listOf(HandPose.OPEN),handFacings=listOf(HandFacing.PALM),
        imageWidth=640,imageHeight=480,palmTiltDegrees=listOf(10f),
        handPoints=listOf(PalmCaptureFixture.points(shift)))
    @Test fun postFocusRequiresOneSecondOfFreshImageEvidenceThenExpires() {
        val gate=HandCaptureMotionGate(); val permission=HandFocusPermission()
        permission.begin(1000); permission.afterFocus(1200)
        val a=frame(1300); val c=frame(2300)
        permission.observePreparedFrame(a.analysisStartedAtMs,gate.update(a,1400),1400)
        assertFalse(permission.canCapture(a.analysisStartedAtMs,1400))
        assertFalse(gate.update(a,1450))
        for(at in listOf(1800L,2200L)) {
            permission.observePreparedFrame(at,gate.update(frame(at),at+100),at+100)
            assertFalse(permission.canCapture(at,at+100))
        }
        permission.observePreparedFrame(c.analysisStartedAtMs,gate.update(c,2400),2400)
        assertTrue(permission.canCapture(c.analysisStartedAtMs,2400))
        assertTrue(permission.expire(3101)); assertFalse(permission.canCapture(c.analysisStartedAtMs,3101))
    }
    @Test fun movementBadPoseAndPersonSideChangeRequireNewEvidence() {
        val gate=HandCaptureMotionGate()
        assertFalse(gate.update(frame(1000),1100))
        assertFalse(gate.update(frame(1600,90f),1700))
        assertFalse(gate.update(frame(2200).copy(handPoses=listOf(HandPose.CLOSED)),2300))
        assertFalse(gate.update(frame(2800),2900))
        assertFalse(gate.update(frame(3400).copy(handSides=listOf(HandSide.LEFT)),3500))
    }
    @Test fun gateResetAndStaleFrameCannotReuseOldHold() {
        val gate=HandCaptureMotionGate()
        gate.update(frame(1000),1100); gate.reset()
        assertFalse(gate.update(frame(1600),1700))
        assertFalse(gate.update(frame(2200),3100))
        assertFalse(gate.update(frame(3200),3300))
    }
    @Test fun adjacentObservationsCannotImmediatelyAuthorizeShutter() {
        val gate=HandCaptureMotionGate()
        assertFalse(gate.update(frame(1000),1050))
        assertFalse(gate.update(frame(1001),1051))
        assertFalse(gate.update(frame(1100),1150))
        assertEquals(.1f,gate.progress,.001f) // 2026-12-03: 100 ms of a 1000 ms hold
    }
    @Test fun changedImageGeometryRequiresANewFullHold() {
        val gate=HandCaptureMotionGate()
        val original=frame(1000)
        assertFalse(gate.update(original,1050))
        val resized=frame(1400).copy(imageWidth=1280,imageHeight=960,
            handPoints=original.handPoints.map { hand -> hand.map { point ->
                PointF().apply { x=point.x*2; y=point.y*2 }
            } })
        assertFalse(gate.update(resized,1450))
        assertFalse(gate.update(resized.copy(analysisStartedAtMs=1800),1850))
        assertEquals(.4f,gate.progress,.001f)
        assertFalse(gate.update(resized.copy(analysisStartedAtMs=2200),2250))
        assertTrue(gate.update(resized.copy(analysisStartedAtMs=2400),2450))
    }
    @Test fun gradualDriftCannotAccumulateAStillHold() {
        val gate=HandCaptureMotionGate()
        // 2026-12-03: 1 s hold; the drift must still cross the 6% start-anchor limit within one hold.
        for(i in 0..8) assertFalse(gate.update(frame(1000L+i*500,shift=i*25f),1100L+i*500))
        assertTrue(gate.progress<1f)
    }
    @Test fun callbackLatencyCannotSubstituteForImageHoldTime() {
        val gate=HandCaptureMotionGate()
        assertFalse(gate.update(frame(1000),1000))
        assertFalse(gate.update(frame(1250),1950))
        assertFalse(gate.update(frame(1500),2200))
        assertFalse(gate.update(frame(1750),2450))
        assertEquals(.75f,gate.progress,.001f)
        assertTrue(gate.update(frame(2000),2700))
    }
    @Test fun missingHandAndLongFrameGapRestartTheHold() {
        val gate=HandCaptureMotionGate()
        gate.update(frame(1000),1100);gate.update(frame(2000),2100)
        assertFalse(gate.update(frame(2500).copy(handCount=0),2600))
        assertEquals(0f,gate.progress,0f)
        assertFalse(gate.update(frame(3000),3100))
        assertFalse(gate.update(frame(5000),5100))
        assertEquals(0f,gate.progress,0f)
    }
    @Test fun configurableHoldKeepsItsDurationAndDefaultIsOneSecond() {
        val defaultGate=HandCaptureMotionGate()
        assertFalse(defaultGate.update(frame(1000),1050))
        assertFalse(defaultGate.update(frame(1500),1550))
        assertTrue(defaultGate.update(frame(2000),2050))

        val overrideGate=HandCaptureMotionGate(requiredHoldMs=2000L)
        assertFalse(overrideGate.update(frame(1000),1050))
        assertFalse(overrideGate.update(frame(1500),1550))
        assertFalse(overrideGate.update(frame(2000),2050))
        assertFalse(overrideGate.update(frame(2900),2950))
        assertTrue(overrideGate.update(frame(3000),3050))
    }
}
