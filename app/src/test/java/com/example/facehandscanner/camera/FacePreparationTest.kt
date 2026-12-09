package com.example.facehandscanner.camera

import org.junit.Assert.*
import org.junit.Test

class FacePreparationTest {
    private fun face(id: Int = 1, x: Float = 0.5f) = FaceHoldSample(x, 0.5f, 0.4f, 0.5f, id)

    @Test fun briefPausePreservesGoodTimeButNeverCountsBadTime() {
        val g = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        g.update(face(), true, 1000, 1000)
        g.update(face(), true, 1500, 1500)
        g.pause(1600, 1600)
        assertFalse(g.update(face(), true, 1700, 1700))
        assertEquals(0.5f, g.progress, 0.001f)
        assertFalse(g.update(face(), true, 2000, 2000))
        assertTrue(g.update(face(), true, 2200, 2200))
    }
    @Test fun longPauseCannotReuseEarlierHold() {
        val g = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        g.update(face(), true, 1000, 1000)
        g.update(face(), true, 1500, 1500)
        g.pause(2400, 2400)
        assertFalse(g.update(face(), true, 2500, 2500))
        assertEquals(0f, g.progress, 0f)
    }
    @Test fun oneBorderlineFrameAt600msCadencePreservesOnlyPreviouslyGoodTime() {
        val g=FaceAutoCaptureGate(requiredHoldMs = 1000L)
        g.update(face(),true,1000,1500);g.update(face(),true,1600,2100)
        assertEquals(.6f,g.progress,.001f)
        g.pause(2200,2700)
        assertFalse(g.update(face(),true,2800,3300))
        assertEquals(.6f,g.progress,.001f)
        assertTrue(g.update(face(),true,3400,3900))
    }
    @Test fun repeatedBorderlineFramesCannotRetainHoldIndefinitely() {
        val g=FaceAutoCaptureGate(requiredHoldMs = 1000L)
        g.update(face(),true,1000,1000);g.update(face(),true,1500,1500)
        g.pause(1600,1600);g.pause(2200,2200);g.pause(2500,2500)
        assertEquals(0f,g.progress,0f)
        assertFalse(g.update(face(),true,2600,2600))
        assertEquals(0f,g.progress,0f)
    }
    @Test fun duplicatePauseCannotExtendThePauseBudget() {
        val g=FaceAutoCaptureGate(requiredHoldMs = 1000L)
        g.update(face(),true,1000,1000);g.update(face(),true,1500,1500)
        g.pause(1600,1600);g.pause(1600,1700);g.pause(1500,1700)
        assertFalse(g.update(face(),true,2450,2450));assertEquals(0f,g.progress,0f)
    }
    @Test fun personChangeAfterPauseCannotReuseHold() {
        val g = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        g.update(face(), true, 1000, 1000)
        g.update(face(), true, 1500, 1500)
        g.pause(1600, 1600)
        assertFalse(g.update(face(id = 2), true, 1700, 1700))
        assertEquals(0f, g.progress, 0f)
    }
    @Test fun placementBoundaryHasSmallExitMarginButStillRejectsLargeFaces() {
        val guide = androidx.compose.ui.geometry.Rect(0f, 0f, 100f, 100f)
        val borderline = androidx.compose.ui.geometry.Rect(2f, 10f, 98f, 90f) // width 0.96: above 0.95, within +0.04
        assertEquals(FacePlacementStatus.TOO_CLOSE, FacePlacementRules.assess(listOf(borderline), guide))
        assertEquals(FacePlacementStatus.READY, FacePlacementRules.assess(listOf(borderline), guide, true))
        val large = androidx.compose.ui.geometry.Rect(1f, 1f, 99f, 99f)
        assertEquals(FacePlacementStatus.TOO_CLOSE, FacePlacementRules.assess(listOf(large), guide, true))
    }
    @Test fun graceStartsWhenInstructionIsDisplayedNotWhenOldFrameWasTaken() {
        val gate = FaceLookAtLensGate()
        assertFalse(gate.update(face(), true, 1000, 1300))
        assertFalse(gate.update(face(), true, 1600, 1600))
        assertFalse(gate.update(face(), true, 2100, 2100))
        assertTrue(gate.update(face(), true, 2300, 2300))
    }
    @Test fun invalidAndStaleFramesRestartInstruction() {
        val gate = FaceLookAtLensGate()
        gate.update(face(), true, 1000, 1000)
        gate.update(face(), true, 1500, 1500)
        assertFalse(gate.update(face(), false, 1900, 1900))
        assertFalse(gate.update(face(), true, 2000, 2000))
        assertFalse(gate.update(face(), true, 2100, 3000))
        assertFalse(gate.update(face(), true, 3100, 3100))
    }
    @Test fun repeatedFramesAndLongGapsCannotCompleteGrace() {
        val gate = FaceLookAtLensGate()
        gate.update(face(), true, 1000, 1000)
        assertFalse(gate.update(face(), true, 1000, 1700))
        assertFalse(gate.update(face(), true, 900, 1700))
        assertFalse(gate.update(face(), true, 2500, 2500))
    }
    @Test fun newPersonMovementAndExplicitResetRestartGrace() {
        val gate = FaceLookAtLensGate()
        gate.update(face(), true, 1000, 1000)
        gate.update(face(), true, 1500, 1500)
        assertFalse(gate.update(face(id = 2), true, 2000, 2000))
        assertFalse(gate.update(face(id = 2, x = 0.7f), true, 2500, 2500))
        gate.reset()
        assertFalse(gate.update(face(), true, 3000, 3000))
    }
    @Test fun gracePeriodDoesNotAccumulateHoldTime() {
        val look = FaceLookAtLensGate()
        val hold = FaceAutoCaptureGate(requiredHoldMs = 1000L)
        for (t in listOf(1000L, 1500L)) {
            assertFalse(look.update(face(), true, t, t))
            hold.reset()
        }
        assertTrue(look.update(face(), true, 2000, 2000))
        assertFalse(hold.update(face(), true, 2000, 2000))
        assertEquals(0f, hold.progress, 0f)
        assertFalse(hold.update(face(), true, 2500, 2500))
        assertTrue(hold.update(face(), true, 3000, 3000))
    }
    @Test fun pitchAndOpenEyeBoundaries() {
        val e = FaceFeatureEvidence(0f, 0f, 0f, true, true, true, true, 0.9f, 0.9f)
        for (pitch in listOf(-25.01f, 25.01f, -30f, 30f))
            assertEquals(FaceFeatureStatus.TURN_FORWARD, FaceCaptureRules.featureStatus(e.copy(pitch = pitch)))
        for (pitch in listOf(-25f, -20f, 0f, 20f, 25f))
            assertEquals(FaceFeatureStatus.READY, FaceCaptureRules.featureStatus(e.copy(pitch = pitch)))
        assertEquals(FaceFeatureStatus.EYES_UNAVAILABLE, FaceCaptureRules.featureStatus(e.copy(leftEyeOpen = 0.49f)))
    }
    @Test fun invalidAccessoryOutputCannotPass() {
        assertEquals(FaceAccessoryStatus.UNAVAILABLE, FaceAccessoryRules.assess(null))
        for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY, -0.01f, 1.01f))
            assertEquals(FaceAccessoryStatus.UNAVAILABLE, FaceAccessoryRules.assess(FaceAccessoryEvidence(bad, 0f, 0f)))
    }
    @Test fun independentAccessoryHeadsAndAmbiguousScores() {
        assertEquals(FaceAccessoryStatus.CLEAR, FaceAccessoryRules.assess(FaceAccessoryEvidence(0.01f, 0.01f, 0.01f)))
        assertEquals(FaceAccessoryStatus.HAT, FaceAccessoryRules.assess(FaceAccessoryEvidence(0.99f, 0.01f, 0.01f)))
        assertEquals(FaceAccessoryStatus.SUNGLASSES, FaceAccessoryRules.assess(FaceAccessoryEvidence(0.01f, 0.99f, 0.01f)))
        assertEquals(FaceAccessoryStatus.MASK, FaceAccessoryRules.assess(FaceAccessoryEvidence(0.99f, 0.99f, 0.99f)))
        assertEquals(FaceAccessoryStatus.UNCERTAIN, FaceAccessoryRules.assess(FaceAccessoryEvidence(0.55f, 0.01f, 0.01f)))
    }
    @Test fun flatAndInvalidImagesFailSharpness() {
        assertFalse(FaceImageQuality.isSharp(FaceImageQuality.variance(FloatArray(96 * 96) { 120f })))
        assertTrue(checkNotNull(FaceImageQuality.variance(FloatArray(192 * 192) { 120f }, 192)) <= FaceImageQuality.MIN_LAPLACIAN_VARIANCE)
        assertNull(FaceImageQuality.variance(FloatArray(96 * 96) { 120f }, 192))
        assertNull(FaceImageQuality.variance(FloatArray(4), 2))
        assertNull(FaceImageQuality.variance(FloatArray(4)))
        assertNull(FaceImageQuality.variance(FloatArray(96 * 96) { Float.NaN }))
        assertFalse(FaceImageQuality.isSharp(null))
        assertFalse(FaceImageQuality.isSharp(Float.POSITIVE_INFINITY))
        assertFalse(FaceImageQuality.isSharpPhoto(null))
        assertFalse(FaceImageQuality.isSharpPhoto(Float.NaN))
    }
    @Test fun capturedPhotoNeedsMoreDetailThanThePreviewGate() {
        assertTrue(FaceImageQuality.isSharpPhoto(94f))
        assertTrue(FaceImageQuality.isSharpPhoto(97f))
        assertTrue(FaceImageQuality.isSharpPhoto(108f))
        assertTrue(FaceImageQuality.isSharpPhoto(90f))
        assertFalse(FaceImageQuality.isSharpPhoto(89.9f))
        assertFalse(FaceImageQuality.isSharpPhoto(46f))
        assertFalse(FaceImageQuality.isSharpPhoto(70f))
        assertTrue(FaceImageQuality.isSharp(56f))
        assertEquals(192, FaceImageQuality.PHOTO_SIZE)
        assertEquals(96, FaceImageQuality.SIZE)
    }
    private fun checkerAndBlurred(n: Int): Pair<FloatArray, FloatArray> {
        val sharp = FloatArray(n * n) { i -> if ((i / n / 6 + i % n / 6) % 2 == 0) 40f else 210f }
        var blurred = sharp.copyOf()
        repeat(12) {
            val prior = blurred
            blurred = FloatArray(n * n) { i ->
                val y = i / n; val x = i % n
                var sum = 0f
                for (dy in -1..1) for (dx in -1..1) sum += prior[(y + dy).coerceIn(0, n - 1) * n + (x + dx).coerceIn(0, n - 1)]
                sum / 9f
            }
        }
        return sharp to blurred
    }
    @Test fun blurReducesDetailOnFixedSizeImage() {
        val (sharp, blurred) = checkerAndBlurred(FaceImageQuality.SIZE)
        assertTrue(FaceImageQuality.isSharp(FaceImageQuality.variance(sharp)))
        assertTrue(checkNotNull(FaceImageQuality.variance(blurred)) < checkNotNull(FaceImageQuality.variance(sharp)) / 10f)
        val n = FaceImageQuality.PHOTO_SIZE
        val (sharp192, blurred192) = checkerAndBlurred(n)
        assertTrue(FaceImageQuality.isSharpPhoto(FaceImageQuality.variance(sharp192, n)))
        assertTrue(checkNotNull(FaceImageQuality.variance(blurred192, n)) < checkNotNull(FaceImageQuality.variance(sharp192, n)) / 10f)
    }
}
