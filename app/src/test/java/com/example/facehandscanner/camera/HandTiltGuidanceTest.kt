package com.example.facehandscanner.camera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandTiltGuidanceTest {
    @Test
    fun tiltFirstMessageUsesAngleCorrectionOnlyForOpenPose() {
        val angleCorrection = "angle correction"

        assertTrue(HandTiltMessage.forTiltFirst(HandPose.OPEN, angleCorrection) == angleCorrection)
        assertTrue(HandTiltMessage.forTiltFirst(HandPose.UNKNOWN, angleCorrection) == HandTiltMessage.CUP_OR_TILT_MESSAGE)
        assertTrue(HandTiltMessage.forTiltFirst(HandPose.CLOSED, angleCorrection) == HandTiltMessage.CUP_OR_TILT_MESSAGE)
        assertTrue(HandTiltMessage.forTiltFirst(null, angleCorrection) == HandTiltMessage.CUP_OR_TILT_MESSAGE)
    }

    @Test
    fun cupOrTiltMessageHasExactThaiText() {
        assertTrue(HandTiltMessage.CUP_OR_TILT_MESSAGE == "แบมือให้ตรง ไม่งุ้มมือ กางนิ้วทั้งห้า แล้วหันฝ่ามือตรงเข้ากล้อง")
    }

    @Test
    fun activatesAfterThreeConsecutiveOverLimitFramesAndResetsBelowLimit() {
        val guidance = HandTiltGuidance()

        assertFalse(guidance.update(1, false, 31f))
        assertFalse(guidance.update(1, false, 32f))
        assertTrue(guidance.update(1, false, 35f))
        assertFalse(guidance.update(1, false, 25f))
        assertFalse(guidance.update(1, false, 35f))
        assertFalse(guidance.update(1, false, 35f))
        assertTrue(guidance.update(1, false, 35f))
    }

    @Test
    fun invalidFramesResetTheConsecutiveCount() {
        val guidance = HandTiltGuidance()
        val invalidFrames = listOf<Pair<Int, Float?>>(
            0 to 35f,
            2 to 35f,
            1 to null,
            1 to Float.NaN,
            1 to -1f
        )

        for ((handCount, tilt) in invalidFrames) {
            guidance.reset() // 2026-12-08: each case starts from zero (the previous case left one frame counted)
            assertFalse(guidance.update(1, false, 35f))
            assertFalse(guidance.update(1, false, 35f))
            assertFalse(guidance.update(handCount, false, tilt))
            assertFalse(guidance.update(1, false, 35f))
        }

        assertFalse(guidance.update(1, false, 35f))
        assertFalse(guidance.update(1, true, 35f))
        assertFalse(guidance.update(1, false, 35f))
        assertFalse(guidance.update(1, false, 35f))
        assertTrue(guidance.update(1, false, 35f))
    }

    @Test
    fun exactlyThirtyDegreesDoesNotActivate() {
        val guidance = HandTiltGuidance()

        repeat(5) { assertFalse(guidance.update(1, false, 30f)) }
    }

    @Test
    fun oneRequiredFrameActivatesImmediately() {
        val guidance = HandTiltGuidance(framesRequired = 1)

        assertTrue(guidance.update(1, false, 31f))
    }
}
