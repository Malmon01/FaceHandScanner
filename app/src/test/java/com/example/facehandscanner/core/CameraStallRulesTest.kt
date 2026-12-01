package com.example.facehandscanner.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraStallRulesTest {
    @Test fun notWatchingNeverStalls() {
        assertFalse(CameraStallRules.stalled(100_000, 0, 0))
        val clock = CameraFrameClock()
        assertFalse(clock.stalled(100_000))
    }

    @Test fun firstFrameGetsLongerAllowance() {
        assertFalse(CameraStallRules.stalled(1000 + CameraStallRules.FIRST_FRAME_MS, 1000, 0))
        assertTrue(CameraStallRules.stalled(1001 + CameraStallRules.FIRST_FRAME_MS, 1000, 0))
    }

    @Test fun measuredNormalGapsDoNotStall() {
        // Largest normal gap measured on Redmi 9C: 263 ms.
        assertFalse(CameraStallRules.stalled(10_263, 1000, 10_000))
        assertFalse(CameraStallRules.stalled(10_000 + CameraStallRules.FRAME_GAP_MS, 1000, 10_000))
    }

    @Test fun framesStoppingStalls() {
        assertTrue(CameraStallRules.stalled(10_001 + CameraStallRules.FRAME_GAP_MS, 1000, 10_000))
    }

    @Test fun frameFromBeforeRestartDoesNotCount() {
        // Resumed at 20 s; the last frame was at 10 s, before the restart: use the first-frame allowance.
        assertFalse(CameraStallRules.stalled(20_000 + CameraStallRules.FRAME_GAP_MS + 1, 20_000, 10_000))
        assertTrue(CameraStallRules.stalled(20_001 + CameraStallRules.FIRST_FRAME_MS, 20_000, 10_000))
    }

    @Test fun clockStartStop() {
        val clock = CameraFrameClock()
        clock.start(1000)
        clock.onFrame(2000)
        assertFalse(clock.stalled(4000))
        assertTrue(clock.stalled(2001 + CameraStallRules.FRAME_GAP_MS))
        clock.stop()
        assertFalse(clock.stalled(100_000))
    }
}
