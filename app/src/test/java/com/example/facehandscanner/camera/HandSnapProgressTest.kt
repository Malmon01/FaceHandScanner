package com.example.facehandscanner.camera

import android.graphics.PointF
import org.junit.Assert.*
import org.junit.Test

class HandSnapProgressTest {
    // android.jar constructors are stubbed in local tests: populate public fields explicitly.
    private fun frame(at: Long, side: HandSide = HandSide.RIGHT, shift: Float = 0f) =
        HandFrameResult(handCount = 1, analysisStartedAtMs = at,
            handSides = listOf(side), imageWidth = 1000, imageHeight = 1000,
            handPoints = listOf((0..20).map { PointF().apply { x = 300f + (it % 5) * 50f + shift; y = 250f + (it / 5) * 80f } }))

    @Test fun progressRequiresFreshDistinctStableFramesAndOriginalHoldDuration() {
        val gate = HandSnapCaptureGate()
        assertFalse(gate.update(frame(1000), true, 1000))
        assertTrue(gate.isHolding); assertEquals(0f, gate.progress, 0f)
        assertFalse(gate.update(frame(1400), true, 1400))
        assertEquals(0.5f, gate.progress, 0.001f)
        assertTrue(gate.update(frame(1800), true, 1800))
        assertEquals(1f, gate.progress, 0f)
    }
    @Test fun repeatedOrOutOfOrderImageDoesNotAdvanceProgressOrAuthorizeCapture() {
        val gate = HandSnapCaptureGate()
        gate.update(frame(1000), true, 1000)
        assertFalse(gate.update(frame(1000), true, 1900))
        assertFalse(gate.update(frame(999), true, 1900))
        assertEquals(0f, gate.progress, 0f)
    }
    @Test fun movementAndSideChangesRestartTheHold() {
        val gate = HandSnapCaptureGate()
        gate.update(frame(1000), true, 1000)
        gate.update(frame(1400), true, 1400)
        assertFalse(gate.update(frame(1800, shift = 150f), true, 1800))
        assertEquals(0f, gate.progress, 0f)
        gate.update(frame(2200, shift = 150f), true, 2200)
        assertFalse(gate.update(frame(2600, side = HandSide.LEFT, shift = 150f), true, 2600))
        assertEquals(0f, gate.progress, 0f)
    }
    @Test fun invalidQualityStaleFutureAndResetClearTheBorder() {
        val gate = HandSnapCaptureGate()
        gate.update(frame(1000), true, 1000)
        gate.update(frame(1400), true, 1400)
        assertFalse(gate.update(frame(1800), false, 1800))
        assertEquals(0f, gate.progress, 0f); assertFalse(gate.isHolding)
        assertFalse(gate.update(frame(1000), true, 3000))
        assertFalse(gate.update(frame(4000), true, 3000))
        gate.update(frame(4000), true, 4000)
        gate.reset()
        assertEquals(0f, gate.progress, 0f); assertFalse(gate.isHolding)
    }
}
